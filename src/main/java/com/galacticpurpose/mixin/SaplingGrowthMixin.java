package com.galacticpurpose.mixin;

import com.galacticpurpose.food.ExoNutritionTicker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents exposed outdoor saplings from growing into trees under TERMINAL/Red-Giant/exoplanet sky hazards,
 * encouraging indoor subterranean/greenhouse forestry or relocating to Sanctuary.
 */
@Mixin(SaplingBlock.class)
public abstract class SaplingGrowthMixin {
	@Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
	private void galacticpurpose$haltExposedSaplingGrowth(
		BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci
	) {
		if (ExoNutritionTicker.shouldBlockCropGrowth(level, pos)) {
			ci.cancel();
		}
	}

	@Inject(method = "isValidBonemealTarget", at = @At("HEAD"), cancellable = true)
	private void galacticpurpose$preventExposedSaplingBonemealCheck(
		LevelReader level, BlockPos pos, BlockState state, CallbackInfoReturnable<Boolean> cir
	) {
		if (level instanceof ServerLevel serverLevel && ExoNutritionTicker.shouldBlockCropGrowth(serverLevel, pos)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "performBonemeal", at = @At("HEAD"), cancellable = true)
	private void galacticpurpose$preventExposedSaplingBonemeal(
		ServerLevel level, RandomSource random, BlockPos pos, BlockState state, CallbackInfo ci
	) {
		if (ExoNutritionTicker.shouldBlockCropGrowth(level, pos)) {
			ci.cancel();
		}
	}
}
