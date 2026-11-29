package com.galacticpurpose.client.render;

import com.galacticpurpose.block.MagnetosphereTowerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Lightweight, high-FPS additive sky-beam & rotating dipole plasma rings renderer for powered
 * Magnetosphere Spires (140-block orbital dipole beam for full 7x9x7 Spires; 18-block local dome beacon
 * for standalone base shield units!). Renders only ~44 quads -> zero FPS drop!
 */
public class MagnetosphereTowerRenderer implements BlockEntityRenderer<MagnetosphereTowerBlockEntity> {

	public MagnetosphereTowerRenderer(BlockEntityRendererProvider.Context ctx) {
	}

	@Override
	public void render(
		MagnetosphereTowerBlockEntity tower,
		float partialTick,
		PoseStack poseStack,
		MultiBufferSource bufferSource,
		int packedLight,
		int packedOverlay
	) {
		if (!tower.isActive()) {
			return;
		}
		boolean fullSpire = tower.isSpireComplete();
		long gameTime = tower.getLevel() != null ? tower.getLevel().getGameTime() : 0L;
		float time = (gameTime + partialTick) * 0.05f;
		float pulse = 0.85f + 0.15f * Mth.sin(time * 3.2f);

		VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());
		poseStack.pushPose();
		poseStack.translate(0.5, 0.9, 0.5);
		Matrix4f mat = poseStack.last().pose();

		float beamHeight = fullSpire ? 140.0f : 18.0f;
		float innerR = (fullSpire ? 0.42f : 0.16f) * pulse;
		float outerR = (fullSpire ? 1.15f : 0.40f) * pulse;

		// Inner bright cyan-white core column (4 crossed faces = 8 quads)
		drawBeamColumn(vc, mat, innerR, beamHeight, time * 1.4f, 0.72f, 0.96f, 1.0f, fullSpire ? 0.68f : 0.48f);
		// Outer glowing cyan-violet dipole sheath
		drawBeamColumn(vc, mat, outerR, beamHeight, -time * 0.8f, fullSpire ? 0.34f : 0.18f, 0.72f, 1.0f, fullSpire ? 0.28f : 0.18f);

		// Rotating magnetic containment torus rings above the emitter lens
		if (fullSpire) {
			drawHorizontalPlasmaRing(vc, mat, 6.8f, 2.5f, 3.15f, time * 1.1f, 0.32f, 0.88f, 1.0f, 0.55f);
			drawHorizontalPlasmaRing(vc, mat, 11.5f, 3.4f, 4.10f, -time * 0.75f, 0.62f, 0.44f, 1.0f, 0.42f);
		} else {
			drawHorizontalPlasmaRing(vc, mat, 2.2f, 0.95f, 1.35f, time * 1.4f, 0.22f, 0.86f, 1.0f, 0.42f);
		}

		poseStack.popPose();
	}

	private static void drawBeamColumn(
		VertexConsumer vc, Matrix4f mat, float r, float height, float rotAngle,
		float red, float green, float blue, float alpha
	) {
		int sides = 6;
		for (int i = 0; i < sides; i++) {
			float a0 = rotAngle + (float) (i * Math.PI * 2.0 / sides);
			float a1 = rotAngle + (float) ((i + 1) * Math.PI * 2.0 / sides);
			float x0 = Mth.cos(a0) * r, z0 = Mth.sin(a0) * r;
			float x1 = Mth.cos(a1) * r, z1 = Mth.sin(a1) * r;
			vc.addVertex(mat, x0, 0.0f, z0).setColor(red, green, blue, alpha);
			vc.addVertex(mat, x1, 0.0f, z1).setColor(red, green, blue, alpha);
			vc.addVertex(mat, x1, height, z1).setColor(red, green, blue, 0.02f);
			vc.addVertex(mat, x0, height, z0).setColor(red, green, blue, 0.02f);
		}
	}

	private static void drawHorizontalPlasmaRing(
		VertexConsumer vc, Matrix4f mat, float y, float rIn, float rOut, float rotAngle,
		float red, float green, float blue, float alpha
	) {
		int segs = 16;
		for (int i = 0; i < segs; i++) {
			float a0 = rotAngle + (float) (i * Math.PI * 2.0 / segs);
			float a1 = rotAngle + (float) ((i + 1) * Math.PI * 2.0 / segs);
			float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
			float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
			vc.addVertex(mat, c0 * rIn, y, s0 * rIn).setColor(red, green, blue, alpha);
			vc.addVertex(mat, c0 * rOut, y, s0 * rOut).setColor(red, green, blue, 0.05f);
			vc.addVertex(mat, c1 * rOut, y, s1 * rOut).setColor(red, green, blue, 0.05f);
			vc.addVertex(mat, c1 * rIn, y, s1 * rIn).setColor(red, green, blue, alpha);
		}
	}

	@Override
	public boolean shouldRenderOffScreen(MagnetosphereTowerBlockEntity blockEntity) {
		return blockEntity.isActive();
	}

	@Override
	public int getViewDistance() {
		return 256;
	}
}
