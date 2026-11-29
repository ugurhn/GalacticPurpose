package com.galacticpurpose.client.mixin;

import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.entity.StarshipSeatEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds Zero-G floating astronaut limb posture inside orbital_transit and a seated
 * hands-on-flight-yoke posture when piloting the Horizon Lander or Bridge Command Chair.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends LivingEntity> {
	@Shadow @Final public ModelPart rightArm;
	@Shadow @Final public ModelPart leftArm;
	@Shadow @Final public ModelPart rightLeg;
	@Shadow @Final public ModelPart leftLeg;

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void galacticpurpose$applyAstronautPostures(
		T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci
	) {
		if (entity.getVehicle() instanceof InterstellarShipEntity || entity.getVehicle() instanceof StarshipSeatEntity) {
			// Seated pilot hands reaching cleanly onto forward flight yoke
			this.rightArm.xRot = -0.78f;
			this.leftArm.xRot = -0.78f;
			this.rightArm.yRot = -0.22f;
			this.leftArm.yRot = 0.22f;
			return;
		}
		if (!entity.onGround() && entity.level().dimension().location().getPath().equals("orbital_transit")) {
			// Weightless Zero-G floating posture
			float drift = Mth.sin(ageInTicks * 0.08f);
			this.rightArm.zRot = 0.38f + drift * 0.14f;
			this.leftArm.zRot = -0.38f - drift * 0.14f;
			this.rightArm.xRot = -0.25f + Mth.cos(ageInTicks * 0.07f) * 0.16f;
			this.leftArm.xRot = -0.25f - Mth.cos(ageInTicks * 0.07f) * 0.16f;
			this.rightLeg.xRot = 0.18f + drift * 0.12f;
			this.leftLeg.xRot = -0.14f - drift * 0.12f;
		}
	}
}
