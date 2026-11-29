package com.galacticpurpose.client.mixin;

import com.galacticpurpose.client.hud.ClientClimateState;
import com.galacticpurpose.client.hud.ClientStellarState;
import com.galacticpurpose.stellar.StellarStage;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Plunges Overworld horizon distance fog into deep starlight midnight during SOLAR_VOIDED_DARKNESS.
 */
@Mixin(DimensionSpecialEffects.OverworldEffects.class)
public abstract class OverworldFogEffectsMixin {
	@Inject(method = "getBrightnessDependentFogColor", at = @At("RETURN"), cancellable = true)
	private void galacticpurpose$darkenStarlessHorizonFog(
		Vec3 fogColor, float daylight, CallbackInfoReturnable<Vec3> cir
	) {
		if (ClientClimateState.isActiveInDimension() && ClientStellarState.stage() == StellarStage.SOLAR_VOIDED_DARKNESS) {
			cir.setReturnValue(new Vec3(0.012, 0.015, 0.032));
		}
	}
}
