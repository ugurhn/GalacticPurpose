package com.galacticpurpose.mixin;

import com.galacticpurpose.compat.SpaceCompatManager;
import com.galacticpurpose.ship.OrbitalTransitManager;
import com.galacticpurpose.terraforming.MarsTerraformingState;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents melted Martian lakes from refreezing once liquid water is unlocked, and strictly blocks
 * vanilla snow/ice accumulation in the zero-G Orbital Transit vacuum and dry Cryo-Void Nyx-0.
 */
@Mixin(Biome.class)
public abstract class BiomePrecipitationMixin {
	@Inject(method = "shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Z)Z", at = @At("HEAD"), cancellable = true)
	private void galacticpurpose$preventRefreezeAndSpaceIce(
		LevelReader level, BlockPos pos, boolean mustBeAtEdge, CallbackInfoReturnable<Boolean> cir
	) {
		if (galacticpurpose$blockFreezingIn(level)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "shouldSnow(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z", at = @At("HEAD"), cancellable = true)
	private void galacticpurpose$preventSpaceAndMarsSnow(
		LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> cir
	) {
		if (galacticpurpose$blockFreezingIn(level)) {
			cir.setReturnValue(false);
		}
	}

	private static boolean galacticpurpose$blockFreezingIn(LevelReader level) {
		if (!(level instanceof ServerLevel sl)) {
			return false;
		}
		ResourceLocation dimId = sl.dimension().location();
		if (sl.dimension().equals(OrbitalTransitManager.ORBITAL_TRANSIT_KEY)
			|| dimId.equals(ExoplanetRoute.NYX_0.dimensionId())) {
			return true;
		}
		return SpaceCompatManager.get().isMars(sl) && MarsTerraformingState.get(sl).snapshot().liquidWaterReady();
	}
}
