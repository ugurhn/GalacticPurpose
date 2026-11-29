package com.galacticpurpose.client.mixin;

import com.galacticpurpose.entity.InterstellarShipEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prevents accidental mid-air dismount when brushing Left Shift while piloting
 * InterstellarShipEntity in Manual Flight mode (requires a deliberate 1.2s hold above 3m AGL).
 */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends Input {
	@Unique
	private int galacticpurpose$airBailTicks = 0;

	@Inject(method = "tick", at = @At("TAIL"))
	private void galacticpurpose$guardMidAirShipDismount(boolean isSneaking, float sneakSlowDownFactor, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !(mc.player.getVehicle() instanceof InterstellarShipEntity ship)) {
			this.galacticpurpose$airBailTicks = 0;
			return;
		}
		boolean airborneManual = ship.shipMode() == InterstellarShipEntity.MODE_MANUAL_FLIGHT
			&& ship.groundAltitude() > 3.0f;
		if (!airborneManual) {
			this.galacticpurpose$airBailTicks = 0;
			return;
		}
		if (this.shiftKeyDown) {
			this.galacticpurpose$airBailTicks++;
			if (this.galacticpurpose$airBailTicks < 12) {
				this.shiftKeyDown = false;
				if (this.galacticpurpose$airBailTicks == 1 || this.galacticpurpose$airBailTicks % 6 == 0) {
					float rem = Math.max(0.1f, (12 - this.galacticpurpose$airBailTicks) / 20.0f);
					mc.player.displayClientMessage(
						Component.translatable("message.galacticpurpose.manual_bail_hold", String.format("%.1f", rem))
							.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
						true
					);
				}
			}
		} else {
			this.galacticpurpose$airBailTicks = 0;
		}
	}
}
