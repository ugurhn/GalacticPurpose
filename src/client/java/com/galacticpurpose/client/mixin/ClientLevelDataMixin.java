package com.galacticpurpose.client.mixin;

import com.galacticpurpose.client.hud.ClientMarsState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lowers Mars's horizon cutoff below the lowest Martian canyon floor (Y=-64) so standing
 * in Martian valleys/lakes below Y=63 never triggers vanilla's pitch-black dark-void sky band!
 */
@Mixin(ClientLevel.ClientLevelData.class)
public abstract class ClientLevelDataMixin {
	@Inject(method = "getHorizonHeight", at = @At("HEAD"), cancellable = true)
	private void galacticpurpose$fixMarsLowAltitudeHorizon(
		LevelHeightAccessor level, CallbackInfoReturnable<Double> cir
	) {
		if (ClientMarsState.isActiveInDimension()) {
			cir.setReturnValue(-64.0);
		}
	}
}
