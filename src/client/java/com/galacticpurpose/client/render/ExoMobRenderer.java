package com.galacticpurpose.client.render;

import com.galacticpurpose.GalacticPurpose;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

/**
 * Shared parameterized MobRenderer pairing each planet creature/boss with its dedicated
 * 3D LayerDefinition rig, scale factor, shadow radius, 128x128 UV texture, and bioluminescent emissive EyesLayer.
 */
public class ExoMobRenderer<T extends Mob> extends MobRenderer<T, ExoCreatureModel<T>> {
	private final ResourceLocation texture;
	private final float visualScale;

	public ExoMobRenderer(
		EntityRendererProvider.Context context,
		ModelLayerLocation layer,
		ExoCreatureModel.RigType rigType,
		String textureName,
		float shadowRadius,
		float visualScale
	) {
		super(context, new ExoCreatureModel<>(context.bakeLayer(layer), rigType), shadowRadius);
		this.texture = GalacticPurpose.id("textures/entity/" + textureName + ".png");
		this.visualScale = visualScale;
		RenderType emissiveType = RenderType.eyes(GalacticPurpose.id("textures/entity/" + textureName + "_emissive.png"));
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return emissiveType;
			}
		});
	}

	public static ModelLayerLocation layerFor(String id) {
		return new ModelLayerLocation(GalacticPurpose.id(id), "main");
	}

	@Override
	protected void scale(T entity, PoseStack poseStack, float partialTick) {
		poseStack.scale(this.visualScale, this.visualScale, this.visualScale);
	}

	@Override
	public ResourceLocation getTextureLocation(T entity) {
		return this.texture;
	}
}
