package com.galacticpurpose.client.render;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.entity.WormholeDroneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Sleek 3D hovering quad-thruster sci-fi Wormhole Cargo & Survey Drone renderer.
 */
public class WormholeDroneRenderer extends EntityRenderer<WormholeDroneEntity> {
	private static final ResourceLocation TEX_HULL = GalacticPurpose.id("textures/block/starship_hull_plating.png");
	private static final ResourceLocation TEX_CORE = GalacticPurpose.id("textures/block/starship_light_strip.png");

	public WormholeDroneRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.45f;
	}

	@Override
	public ResourceLocation getTextureLocation(WormholeDroneEntity entity) {
		return TEX_HULL;
	}

	@Override
	public void render(
		WormholeDroneEntity entity,
		float entityYaw,
		float partialTick,
		PoseStack poseStack,
		MultiBufferSource bufferSource,
		int packedLight
	) {
		if (entity.droneMode() == WormholeDroneEntity.MODE_IN_WORMHOLE) {
			return;
		}
		poseStack.pushPose();
		float time = entity.tickCount + partialTick;
		float yaw = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
		poseStack.translate(0.0, 0.45 + Math.sin(time * 0.14f) * 0.05, 0.0);
		poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));

		// Central armored drone body & cargo pod
		VertexConsumer hullVc = bufferSource.getBuffer(RenderType.entitySolid(TEX_HULL));
		Matrix4f m = poseStack.last().pose();
		drawBox(hullVc, m, -0.32f, -0.14f, -0.36f, 0.32f, 0.18f, 0.36f, 200, 212, 224, packedLight);
		// Underslung cargo bay (wider when carrying cargo)
		float bayScale = entity.cargoStackCount() > 0 ? 1.15f : 0.75f;
		drawBox(hullVc, m, -0.22f * bayScale, -0.32f, -0.24f * bayScale, 0.22f * bayScale, -0.14f, 0.24f * bayScale, 145, 160, 178, packedLight);

		// 4 diagonal quad-thruster arms + rotor rings
		float[][] arms = {{-0.48f, -0.46f}, {0.48f, -0.46f}, {-0.48f, 0.46f}, {0.48f, 0.46f}};
		for (float[] a : arms) {
			drawBox(hullVc, m, Math.min(0f, a[0]) - 0.05f, 0.02f, Math.min(0f, a[1]) - 0.05f,
				Math.max(0f, a[0]) + 0.05f, 0.09f, Math.max(0f, a[1]) + 0.05f, 125, 138, 152, packedLight);
			drawBox(hullVc, m, a[0] - 0.13f, -0.02f, a[1] - 0.13f, a[0] + 0.13f, 0.12f, a[1] + 0.13f, 95, 108, 126, packedLight);
		}

		// Glowing optical scanner eye + 4 plasma micro-plumes
		VertexConsumer glowVc = bufferSource.getBuffer(SphereMeshHelper.ENERGY_GLOW);
		int mode = entity.droneMode();
		int r = mode == WormholeDroneEntity.MODE_APPROACH_CORE ? 255 : (entity.cargoStackCount() > 0 ? 80 : 90);
		int g = mode == WormholeDroneEntity.MODE_APPROACH_CORE ? 190 : (entity.cargoStackCount() > 0 ? 255 : 225);
		int b = mode == WormholeDroneEntity.MODE_APPROACH_CORE ? 70 : (entity.cargoStackCount() > 0 ? 150 : 255);
		drawGlowBox(glowVc, m, -0.14f, -0.04f, 0.34f, 0.14f, 0.12f, 0.40f, r, g, b, 230);
		float plumeLen = (mode == WormholeDroneEntity.MODE_IDLE ? 0.16f : 0.34f) + 0.04f * Mth.sin(time * 0.9f);
		for (float[] a : arms) {
			drawGlowBox(glowVc, m, a[0] - 0.06f, -0.02f - plumeLen, a[1] - 0.06f, a[0] + 0.06f, -0.02f, a[1] + 0.06f, 80, 210, 255, 195);
		}

		poseStack.popPose();
		super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
	}

	private static void drawBox(
		VertexConsumer vc, Matrix4f m,
		float x0, float y0, float z0, float x1, float y1, float z1,
		int r, int g, int b, int light
	) {
		quad(vc, m, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, 0, 1, 0, light);
		quad(vc, m, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, r - 35, g - 35, b - 35, 0, -1, 0, light);
		quad(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r - 12, g - 12, b - 12, 0, 0, 1, light);
		quad(vc, m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r - 20, g - 20, b - 20, 0, 0, -1, light);
		quad(vc, m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r - 18, g - 18, b - 18, 1, 0, 0, light);
		quad(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r - 24, g - 24, b - 24, -1, 0, 0, light);
	}

	private static void quad(
		VertexConsumer vc, Matrix4f m,
		float x0, float y0, float z0, float x1, float y1, float z1,
		float x2, float y2, float z2, float x3, float y3, float z3,
		int r, int g, int b, float nx, float ny, float nz, int light
	) {
		int cr = Mth.clamp(r, 0, 255), cg = Mth.clamp(g, 0, 255), cb = Mth.clamp(b, 0, 255);
		vc.addVertex(m, x0, y0, z0).setColor(cr, cg, cb, 255).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
		vc.addVertex(m, x1, y1, z1).setColor(cr, cg, cb, 255).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
		vc.addVertex(m, x2, y2, z2).setColor(cr, cg, cb, 255).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
		vc.addVertex(m, x3, y3, z3).setColor(cr, cg, cb, 255).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
	}

	private static void drawGlowBox(
		VertexConsumer vc, Matrix4f m,
		float x0, float y0, float z0, float x1, float y1, float z1,
		int r, int g, int b, int a
	) {
		glowQuad(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a);
		glowQuad(vc, m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, a);
		glowQuad(vc, m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, a);
		glowQuad(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a);
		glowQuad(vc, m, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, a);
		glowQuad(vc, m, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, r, g, b, a);
	}

	private static void glowQuad(
		VertexConsumer vc, Matrix4f m,
		float x0, float y0, float z0, float x1, float y1, float z1,
		float x2, float y2, float z2, float x3, float y3, float z3,
		int r, int g, int b, int a
	) {
		vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
		vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
		vc.addVertex(m, x2, y2, z2).setColor(r, g, b, a);
		vc.addVertex(m, x3, y3, z3).setColor(r, g, b, a);
	}
}
