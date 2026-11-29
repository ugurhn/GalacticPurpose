package com.galacticpurpose.client.render;

import com.galacticpurpose.block.AetherReactorCoreBlock;
import com.galacticpurpose.block.AetherReactorCoreBlockEntity;
import com.galacticpurpose.client.sound.ClientSoundController;
import com.galacticpurpose.reactor.AetherReactorValidator;
import com.galacticpurpose.registry.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * High-FPS 3D Magnetohydrodynamic plasma core renderer for the 7x7x7 Ultimate Aether Reactor:
 * blazing fusion sphere, counter-rotating magnetic torus rings, geodesic containment flux cage,
 * and 6 axial energy injection beams connecting cleanly to the 6 outer ports.
 */
public class AetherReactorBlockEntityRenderer implements BlockEntityRenderer<AetherReactorCoreBlockEntity> {

	public AetherReactorBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public boolean shouldRenderOffScreen(AetherReactorCoreBlockEntity blockEntity) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 160;
	}

	@Override
	public void render(
		AetherReactorCoreBlockEntity core,
		float partialTick,
		PoseStack poseStack,
		MultiBufferSource buffers,
		int packedLight,
		int packedOverlay
	) {
		Level level = core.getLevel();
		BlockPos pos = core.getBlockPos();
		if (core.isRemoved() || level == null) {
			return;
		}
		BlockState state = level.getBlockState(pos);
		if (!state.is(ModBlocks.AETHER_REACTOR_CORE)) {
			return;
		}
		ClientSoundController.trackAetherReactor(core);

		long gameTime = level.getGameTime();
		if (gameTime - core.clientFrameCheckTick >= 10L || gameTime < core.clientFrameCheckTick) {
			core.clientFrameValid = AetherReactorValidator.validate(level, pos).valid();
			core.clientFrameCheckTick = gameTime;
		}

		boolean valid = core.clientFrameValid;
		boolean active = valid && state.getOptionalValue(AetherReactorCoreBlock.LIT).orElse(false);
		float time = (gameTime + partialTick) * 0.05f;
		float pulse = 0.06f * Mth.sin(time * (active ? 6.5f : 2.2f));
		float radius = valid ? ((active ? 1.06f : 0.72f) + pulse) : 0.34f;

		poseStack.pushPose();
		poseStack.translate(0.5, 0.5, 0.5);

		// 1. Blazing Magnetohydrodynamic Plasma Core
		poseStack.pushPose();
		poseStack.mulPose(Axis.YP.rotation(time * (active ? 1.45f : 0.45f)));
		poseStack.mulPose(Axis.XP.rotation(time * (active ? 0.85f : 0.25f)));
		SphereMeshHelper.drawOpaqueSphere(poseStack, buffers, radius * 0.72f, 22, 225, 255, 255);
		SphereMeshHelper.drawPlasmaCoreSphere(
			poseStack,
			buffers,
			radius,
			active ? 0 : 12,
			active ? 225 : 150,
			255,
			active ? 255 : 120,
			active ? 228 : 220,
			active ? 110 : 255,
			active ? 195 : 120,
			time * (active ? 3.2f : 1.1f)
		);
		poseStack.popPose();

		if (!valid) {
			poseStack.popPose();
			return;
		}

		// 2. Inner Rotating Geodesic Flux Containment Cage
		poseStack.pushPose();
		poseStack.mulPose(Axis.YP.rotation(-time * (active ? 0.75f : 0.25f)));
		poseStack.mulPose(Axis.ZP.rotation(time * 0.32f));
		SphereMeshHelper.drawGeodesicCage(
			poseStack,
			buffers,
			radius * 1.24f,
			active ? 0.030f : 0.018f,
			64,
			230,
			255,
			active ? 175 : 85
		);
		poseStack.popPose();

		// 3. Three Counter-Rotating Toroidal Containment Rings inside the 5x5x5 vacuum chamber
		int ringAlpha = active ? 185 : 95;
		drawTiltedTorusRing(poseStack, buffers, time * (active ? 1.35f : 0.4f), 12.0f, 8.0f, 1.38f, 2.08f, ringAlpha, time, true);
		drawTiltedTorusRing(poseStack, buffers, -time * (active ? 1.65f : 0.5f), 58.0f, 38.0f, 1.34f, 1.98f, ringAlpha, time * 1.2f, false);
		drawTiltedTorusRing(poseStack, buffers, time * (active ? 1.50f : 0.45f), -58.0f, 32.0f, 1.30f, 1.88f, ringAlpha, time * 0.9f, true);

		// 4. Six Axial Magnetic Energy Injection Beams into the Outer 7x7x7 Ports (+-2.58m from center)
		float beamStart = 2.58f;
		float beamEnd = radius * 0.96f;
		float beamW = active ? (0.095f + 0.022f * Mth.sin(time * 8.0f)) : 0.042f;
		int br = active ? 95 : 40;
		int bg = active ? 235 : 175;
		int bb = 255;
		int ba = active ? 205 : 105;

		SphereMeshHelper.drawMultiLayerBeam(poseStack, buffers, beamStart, 0, 0, beamEnd, 0, 0, beamW, br, bg, bb, ba, time);
		SphereMeshHelper.drawMultiLayerBeam(poseStack, buffers, -beamStart, 0, 0, -beamEnd, 0, 0, beamW, br, bg, bb, ba, time);
		SphereMeshHelper.drawMultiLayerBeam(poseStack, buffers, 0, beamStart, 0, 0, beamEnd, 0, beamW, br, bg, bb, ba, time);
		SphereMeshHelper.drawMultiLayerBeam(poseStack, buffers, 0, -beamStart, 0, 0, -beamEnd, 0, beamW, br, bg, bb, ba, time);
		SphereMeshHelper.drawMultiLayerBeam(poseStack, buffers, 0, 0, beamStart, 0, 0, beamEnd, beamW, br, bg, bb, ba, time);
		SphereMeshHelper.drawMultiLayerBeam(poseStack, buffers, 0, 0, -beamStart, 0, 0, -beamEnd, beamW, br, bg, bb, ba, time);

		poseStack.popPose();
	}

	private static void drawTiltedTorusRing(
		PoseStack poseStack,
		MultiBufferSource buffers,
		float spinRad,
		float tiltXDeg,
		float tiltZDeg,
		float rInner,
		float rOuter,
		int alpha,
		float animTime,
		boolean goldAccent
	) {
		poseStack.pushPose();
		poseStack.mulPose(Axis.XP.rotationDegrees(tiltXDeg));
		poseStack.mulPose(Axis.ZP.rotationDegrees(tiltZDeg));
		poseStack.mulPose(Axis.YP.rotation(spinRad));
		float rMid = (rInner + rOuter) * 0.5f;
		SphereMeshHelper.drawSoftAccretionRingXZ(
			poseStack,
			buffers,
			rInner,
			rMid,
			rOuter,
			goldAccent ? 255 : 56,
			goldAccent ? 210 : 225,
			goldAccent ? 88 : 255,
			alpha,
			24,
			200,
			255,
			animTime * 2.2f
		);
		poseStack.popPose();
	}
}
