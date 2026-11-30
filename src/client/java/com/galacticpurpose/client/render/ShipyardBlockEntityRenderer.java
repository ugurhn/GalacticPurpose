package com.galacticpurpose.client.render;

import com.galacticpurpose.block.StarshipWorkbenchBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * High-FPS 3D visual spectacle renderer for the 9x6x9 Multiblock Starship Shipyard:
 * - Incomplete bay: pulses a vivid crimson-gold 3D locator cage directly on the first missing/obstructing block!
 * - Ready / Servicing bay: projects a sleek low-profile holographic alignment ring above the Assembly Pad.
 * - Fabricating (8-second 4-stage spectacle):
 *     1) Full-scale 16m progressive 3D Horizon Lander assembly (hologram -> skids -> fuselage -> wings -> ignition!)
 *     2) 4 articulated corner gantry plasma welding laser beams actively sweeping across each part being welded
 *     3) Blazing impact weld orbs, counter-rotating holographic deck projection rings & completion shockwave halo!
 */
public class ShipyardBlockEntityRenderer implements BlockEntityRenderer<StarshipWorkbenchBlockEntity> {

	public ShipyardBlockEntityRenderer(BlockEntityRendererProvider.Context ctx) {
	}

	@Override
	public void render(
		StarshipWorkbenchBlockEntity be,
		float partialTick,
		PoseStack poseStack,
		MultiBufferSource bufferSource,
		int packedLight,
		int packedOverlay
	) {
		long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
		float animTime = (gameTime + partialTick) * 0.05f;

		// 1. Incomplete 9x6x9 diagnostic 3D highlight box directly over the first missing or obstructing block
		if (!be.isMultiblockValid()) {
			if (!be.missingBlockKey().isEmpty()) {
				BlockPos off = be.missingOffset();
				float pulse = 0.55f + 0.45f * Mth.sin(animTime * 7.5f);
				VertexConsumer glowVc = bufferSource.getBuffer(SphereMeshHelper.ENERGY_GLOW);
				Matrix4f mat = poseStack.last().pose();
				drawWireBox(
					glowVc, mat,
					off.getX() - 0.04f, off.getY() - 0.04f, off.getZ() - 0.04f,
					off.getX() + 1.04f, off.getY() + 1.04f, off.getZ() + 1.04f,
					0.045f,
					255, Math.round(70 + 115 * pulse), 45, Math.round(135 + 85 * pulse)
				);
			}
			return;
		}

		Direction facing = be.consoleFacing();
		Direction back = facing.getOpposite();
		Direction right = facing.getClockWise();
		float padCx = back.getStepX() * 4.0f + 0.5f;
		float padCy = 1.0f;
		float padCz = back.getStepZ() * 4.0f + 0.5f;

		// 2. Ready / Auto-Service subtle holographic bay ring
		if (!be.isFabricating()) {
			VertexConsumer glowVc = bufferSource.getBuffer(SphereMeshHelper.ENERGY_GLOW);
			Matrix4f mat = poseStack.last().pose();
			float pulse = 0.72f + 0.28f * Mth.sin(animTime * 3.0f);
			if (be.isBayOccupied()) {
				drawHorizontalRing(glowVc, mat, padCx, padCy + 0.06f, padCz, 2.75f, 3.05f, animTime * 1.1f, 52, 235, 160, Math.round(75 * pulse));
			} else {
				drawHorizontalRing(glowVc, mat, padCx, padCy + 0.06f, padCz, 1.55f, 1.82f, animTime * 0.9f, 56, 200, 255, Math.round(68 * pulse));
			}
			return;
		}

		// =========================================================================
		// 3. ACTIVE 8-SECOND 3D SHIPYARD LASER-WELDING & HOLOGRAPHIC SPECTACLE!
		// =========================================================================
		float progress = be.clientFabProgress(partialTick);

		// 3A. Full-scale 16m progressive 4-stage Horizon Lander model right on the pad
		poseStack.pushPose();
		poseStack.translate(padCx, padCy, padCz);
		InterstellarShipRenderer.renderConstructionSpectacle(
			poseStack, bufferSource, packedLight, be.targetYaw(), progress, animTime
		);
		poseStack.popPose();

		// 3B. Glowing holographic deck projection rings, 4 sweeping gantry lasers, weld orbs & shockwave
		VertexConsumer glowVc = bufferSource.getBuffer(SphereMeshHelper.ENERGY_GLOW);
		Matrix4f mat = poseStack.last().pose();
		float pulse = 0.80f + 0.20f * Mth.sin(animTime * 12.0f);

		// Counter-rotating holographic pad rings
		drawHorizontalRing(glowVc, mat, padCx, padCy + 0.08f, padCz, 2.55f, 3.05f, animTime * 2.2f, 56, 225, 255, Math.round(145 * pulse));
		drawHorizontalRing(glowVc, mat, padCx, padCy + 0.14f, padCz, 3.85f, 4.25f, -animTime * 1.5f, 255, 196, 68, Math.round(115 * pulse));

		// Rising energy containment ring tracking vertical welding sweep
		float sweepY = padCy + 0.35f + progress * 4.05f;
		float sweepR = 4.45f - 0.85f * progress;
		drawHorizontalRing(glowVc, mat, padCx, sweepY, padCz, sweepR - 0.16f, sweepR + 0.16f, animTime * 3.6f, 110, 245, 255, Math.round(165 * pulse));

		// 4 Corner Overhead Gantry Laser Emitters firing dynamic tracking welding beams!
		int[][] gantryCorners = {{-4, 5, 0}, {4, 5, 0}, {-4, 5, 8}, {4, 5, 8}};
		boolean ignitionPhase = progress >= 0.84f;
		for (int i = 0; i < 4; i++) {
			int side = gantryCorners[i][0];
			int dy = gantryCorners[i][1];
			int depth = gantryCorners[i][2];

			float sx = 0.5f + back.getStepX() * depth + right.getStepX() * side;
			float sy = dy + 0.15f;
			float sz = 0.5f + back.getStepZ() * depth + right.getStepZ() * side;

			double[] off = StarshipWorkbenchBlockEntity.computeWeldFocalOffset(progress, i);
			float tx = padCx + (float) off[0];
			float ty = padCy + (float) off[1];
			float tz = padCz + (float) off[2];

			// Outer glowing plasma sheath (cyan during welding -> radiant gold during final reactor ignition)
			int or = ignitionPhase ? 255 : 48;
			int og = ignitionPhase ? 210 : 220;
			int ob = ignitionPhase ? 95 : 255;
			drawVolumetricBeam(glowVc, mat, sx, sy, sz, tx, ty, tz, 0.17f * pulse, or, og, ob, 145);
			// Blazing white-hot inner laser filament
			drawVolumetricBeam(glowVc, mat, sx, sy, sz, tx, ty, tz, 0.06f, 255, 252, 240, 235);
			// Impact arc flash orb right where the laser meets the hull
			drawPlasmaFlareOrb(glowVc, mat, tx, ty, tz, 0.32f * pulse, 255, 225, 130, 210);
		}

		// Overhead rear/side light-strip harmonic carrier beams during Phase 2..4
		if (progress >= 0.25f) {
			int[][] railNodes = {{-4, 5, 4}, {4, 5, 4}, {0, 5, 8}};
			float focusY = padCy + 1.8f + progress * 1.4f;
			for (int[] node : railNodes) {
				float sx = 0.5f + back.getStepX() * node[2] + right.getStepX() * node[0];
				float sy = node[1] + 0.15f;
				float sz = 0.5f + back.getStepZ() * node[2] + right.getStepZ() * node[0];
				drawVolumetricBeam(glowVc, mat, sx, sy, sz, padCx, focusY, padCz, 0.09f * pulse, 90, 235, 255, 95);
			}
		}

		// 3C. Dramatic Completion Shockwave Halo expanding across the 9x9 deck (86% -> 100%)
		if (progress > 0.86f) {
			float t = Mth.clamp((progress - 0.86f) / 0.14f, 0.0f, 1.0f);
			float rOut = 1.4f + t * 5.6f;
			float rIn = Math.max(0.4f, rOut - 0.65f);
			int a = Math.round((1.0f - t * 0.65f) * 215.0f);
			drawHorizontalRing(glowVc, mat, padCx, padCy + 0.45f + t * 1.2f, padCz, rIn, rOut, animTime * 4.5f, 125, 245, 255, a);
			drawHorizontalRing(glowVc, mat, padCx, padCy + 0.25f, padCz, rIn * 0.85f, rOut * 0.92f, -animTime * 3.0f, 255, 215, 95, Math.round(a * 0.8f));
		}
	}

	private static void drawVolumetricBeam(
		VertexConsumer vc, Matrix4f mat,
		float x0, float y0, float z0,
		float x1, float y1, float z1,
		float halfWidth,
		int r, int g, int b, int a
	) {
		Vector3f dir = new Vector3f(x1 - x0, y1 - y0, z1 - z0);
		if (dir.lengthSquared() < 0.0001f) {
			return;
		}
		dir.normalize();
		Vector3f ref = Math.abs(dir.y) > 0.92f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
		Vector3f sideA = new Vector3f(dir).cross(ref).normalize().mul(halfWidth);
		Vector3f sideB = new Vector3f(dir).cross(sideA).normalize().mul(halfWidth);

		// Two crossed perpendicular quads form a crisp volumetric 3D laser beam from any viewing angle!
		emitRibbon(vc, mat, x0, y0, z0, x1, y1, z1, sideA, r, g, b, a);
		emitRibbon(vc, mat, x0, y0, z0, x1, y1, z1, sideB, r, g, b, a);
	}

	private static void emitRibbon(
		VertexConsumer vc, Matrix4f mat,
		float x0, float y0, float z0,
		float x1, float y1, float z1,
		Vector3f offset,
		int r, int g, int b, int a
	) {
		vc.addVertex(mat, x0 - offset.x, y0 - offset.y, z0 - offset.z).setColor(r, g, b, a);
		vc.addVertex(mat, x0 + offset.x, y0 + offset.y, z0 + offset.z).setColor(r, g, b, a);
		vc.addVertex(mat, x1 + offset.x, y1 + offset.y, z1 + offset.z).setColor(r, g, b, a);
		vc.addVertex(mat, x1 - offset.x, y1 - offset.y, z1 - offset.z).setColor(r, g, b, a);
	}

	private static void drawPlasmaFlareOrb(
		VertexConsumer vc, Matrix4f mat,
		float cx, float cy, float cz, float rad,
		int r, int g, int b, int a
	) {
		// 3 orthogonal glowing diamonds at the weld spark impact point
		vc.addVertex(mat, cx - rad, cy, cz).setColor(r, g, b, a);
		vc.addVertex(mat, cx, cy + rad, cz).setColor(r, g, b, a);
		vc.addVertex(mat, cx + rad, cy, cz).setColor(r, g, b, a);
		vc.addVertex(mat, cx, cy - rad, cz).setColor(r, g, b, a);

		vc.addVertex(mat, cx, cy, cz - rad).setColor(r, g, b, a);
		vc.addVertex(mat, cx, cy + rad, cz).setColor(r, g, b, a);
		vc.addVertex(mat, cx, cy, cz + rad).setColor(r, g, b, a);
		vc.addVertex(mat, cx, cy - rad, cz).setColor(r, g, b, a);

		vc.addVertex(mat, cx - rad, cy, cz).setColor(r, g, b, a);
		vc.addVertex(mat, cx, cy, cz + rad).setColor(r, g, b, a);
		vc.addVertex(mat, cx + rad, cy, cz).setColor(r, g, b, a);
		vc.addVertex(mat, cx, cy, cz - rad).setColor(r, g, b, a);
	}

	private static void drawHorizontalRing(
		VertexConsumer vc, Matrix4f mat,
		float cx, float cy, float cz,
		float rIn, float rOut, float rotAngle,
		int r, int g, int b, int a
	) {
		int segs = 24;
		for (int i = 0; i < segs; i++) {
			float a0 = rotAngle + (float) (i * Math.PI * 2.0 / segs);
			float a1 = rotAngle + (float) ((i + 1) * Math.PI * 2.0 / segs);
			float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
			float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
			vc.addVertex(mat, cx + c0 * rIn, cy, cz + s0 * rIn).setColor(r, g, b, a);
			vc.addVertex(mat, cx + c0 * rOut, cy, cz + s0 * rOut).setColor(r, g, b, Math.max(8, a / 6));
			vc.addVertex(mat, cx + c1 * rOut, cy, cz + s1 * rOut).setColor(r, g, b, Math.max(8, a / 6));
			vc.addVertex(mat, cx + c1 * rIn, cy, cz + s1 * rIn).setColor(r, g, b, a);
		}
	}

	private static void drawWireBox(
		VertexConsumer vc, Matrix4f mat,
		float x0, float y0, float z0, float x1, float y1, float z1,
		float thickness,
		int r, int g, int b, int a
	) {
		// 12 crisp edges of the missing-block diagnostic wireframe cage
		drawVolumetricBeam(vc, mat, x0, y0, z0, x1, y0, z0, thickness, r, g, b, a);
		drawVolumetricBeam(vc, mat, x0, y0, z1, x1, y0, z1, thickness, r, g, b, a);
		drawVolumetricBeam(vc, mat, x0, y0, z0, x0, y0, z1, thickness, r, g, b, a);
		drawVolumetricBeam(vc, mat, x1, y0, z0, x1, y0, z1, thickness, r, g, b, a);

		drawVolumetricBeam(vc, mat, x0, y1, z0, x1, y1, z0, thickness, r, g, b, a);
		drawVolumetricBeam(vc, mat, x0, y1, z1, x1, y1, z1, thickness, r, g, b, a);
		drawVolumetricBeam(vc, mat, x0, y1, z0, x0, y1, z1, thickness, r, g, b, a);
		drawVolumetricBeam(vc, mat, x1, y1, z0, x1, y1, z1, thickness, r, g, b, a);

		drawVolumetricBeam(vc, mat, x0, y0, z0, x0, y1, z0, thickness, r, g, b, a);
		drawVolumetricBeam(vc, mat, x1, y0, z0, x1, y1, z0, thickness, r, g, b, a);
		drawVolumetricBeam(vc, mat, x0, y0, z1, x0, y1, z1, thickness, r, g, b, a);
		drawVolumetricBeam(vc, mat, x1, y0, z1, x1, y1, z1, thickness, r, g, b, a);
	}

	@Override
	public boolean shouldRenderOffScreen(StarshipWorkbenchBlockEntity blockEntity) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 128;
	}
}
