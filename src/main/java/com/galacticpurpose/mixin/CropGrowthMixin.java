package com.galacticpurpose.mixin;

import com.galacticpurpose.food.ExoNutritionTicker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stops and gradually wilts exposed outdoor crops when Overworld reaches TERMINAL collapse,
 * Mars is under Red Giant CME skies, or on hostile exoplanet surfaces without an enclosed greenhouse roof.
 */
@Mixin(CropBlock.class)
public abstract class CropGrowthMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void galacticpurpose$haltExposedCropGrowth(
		BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci
	) {
		if (ExoNutritionTicker.handleHarshRandomTick(level, pos, state, random)) {
			ci.cancel();
		}
	}

	@Inject(method = "isValidBonemealTarget", at = @At("HEAD"), cancellable = true)
	private void galacticpurpose$preventExposedBonemealCheck(
		LevelReader level, BlockPos pos, BlockState state, CallbackInfoReturnable<Boolean> cir
	) {
		if (level instanceof ServerLevel serverLevel && ExoNutritionTicker.shouldBlockCropGrowth(serverLevel, pos)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "performBonemeal", at = @At("HEAD"), cancellable = true)
	private void galacticpurpose$preventExposedBonemeal(
		ServerLevel level, RandomSource random, BlockPos pos, BlockState state, CallbackInfo ci
	) {
		if (ExoNutritionTicker.shouldBlockCropGrowth(level, pos)) {
			ci.cancel();
		}
	}
}
