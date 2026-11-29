package com.galacticpurpose.client.mixin;

import com.galacticpurpose.client.hud.ClientClimateState;
import com.galacticpurpose.client.hud.ClientMarsState;
import com.galacticpurpose.client.hud.ClientStellarState;
import com.galacticpurpose.stellar.StellarStage;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Eliminates dawn/sunset horizon glow when the Solar System has no star (SOLAR_VOIDED_DARKNESS).
 */
@Mixin(DimensionSpecialEffects.class)
public abstract class DimensionSpecialEffectsMixin {
	@Inject(method = "getSunriseColor", at = @At("HEAD"), cancellable = true)
	private void galacticpurpose$disableSunsetWithoutStar(float timeOfDay, float partialTick, CallbackInfoReturnable<float[]> cir) {
		boolean inSolar = ClientClimateState.isActiveInDimension() || ClientMarsState.isActiveInDimension();
		if (inSolar && ClientStellarState.stage() == StellarStage.SOLAR_VOIDED_DARKNESS) {
			cir.setReturnValue(null);
		}
	}
}
