package com.galacticpurpose.client.mixin;

import com.galacticpurpose.client.render.ClientCameraShake;
import com.galacticpurpose.entity.InterstellarShipEntity;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pulls the third-person camera clear of the 16x11 Horizon Lander hull and adds smooth damped
 * cinema camera shake during rocket liftoff, re-entry, CME storms, and Singularity Collapses.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private Entity entity;
	@Shadow
	private float yRot;
	@Shadow
	private float xRot;

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
	private float galacticpurpose$expandShipCameraZoom(float maxZoom) {
		if (this.entity != null && this.entity.getVehicle() instanceof InterstellarShipEntity) {
			return Math.max(maxZoom, 17.5F);
		}
		return maxZoom;
	}

	@Inject(method = "setup", at = @At("TAIL"))
	private void galacticpurpose$applyCinemaShake(
		BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse, float partialTick, CallbackInfo ci
	) {
		float amp = ClientCameraShake.currentAmplitude(partialTick);
		if (amp <= 0.002f || entity == null) {
			return;
		}
		float t = (entity.tickCount + partialTick) * 1.85f;
		float yawOff = (Mth.sin(t * 2.3f) + 0.5f * Mth.cos(t * 4.7f)) * amp * 1.45f;
		float pitchOff = (Mth.cos(t * 2.9f) + 0.5f * Mth.sin(t * 5.3f)) * amp * 1.15f;
		this.setRotation(this.yRot + yawOff, Mth.clamp(this.xRot + pitchOff, -89.5f, 89.5f));
	}
}
