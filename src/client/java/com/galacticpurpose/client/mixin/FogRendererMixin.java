package com.galacticpurpose.client.mixin;

import com.galacticpurpose.client.hud.ClientClimateState;
import com.galacticpurpose.client.hud.ClientMarsState;
import com.galacticpurpose.climate.CollapsePhase;
import com.galacticpurpose.terraforming.SolarStormPhase;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tightens atmospheric terrain fog dynamically during Mars Red Giant CME dust storms,
 * Overworld scorching solar collapse haze, and volcanic Hephaestus ash squalls.
 */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
	@Inject(method = "setupFog", at = @At("TAIL"))
	private static void galacticpurpose$applyPlanetaryAtmosphereFog(
		Camera camera,
		FogRenderer.FogMode fogMode,
		float farPlaneDistance,
		boolean shouldCreateFog,
		float partialTick,
		CallbackInfo ci
	) {
		if (fogMode != FogRenderer.FogMode.FOG_TERRAIN) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		// Active Mars CME solar dust storm: silky-smooth gradual fog fade (suppressed inside Magnetosphere shields!)
		if (ClientMarsState.isActiveInDimension() && ClientMarsState.isRedGiantActive()) {
			float stormStrength = ClientMarsState.smoothStormIntensity();
			if (stormStrength > 0.01f) {
				float leak = Mth.clamp(ClientMarsState.getShelterLeakPercent() / 100.0f, 0.25f, 1.0f);
				float targetEnd = Math.min(farPlaneDistance, Mth.lerp(leak, 72.0f, 34.0f));
				float smoothEnd = Mth.lerp(stormStrength, farPlaneDistance, targetEnd);
				float smoothStart = Mth.lerp(stormStrength, farPlaneDistance * 0.72f, Math.max(4.0f, targetEnd * 0.16f));
				RenderSystem.setShaderFogStart(smoothStart);
				RenderSystem.setShaderFogEnd(smoothEnd);
				return;
			}
		}
		// Overworld CRITICAL / TERMINAL scorching heat-haze
		if (ClientClimateState.isActiveInDimension()) {
			CollapsePhase phase = ClientClimateState.getPhase();
			if (phase == CollapsePhase.TERMINAL) {
				float end = Math.min(farPlaneDistance, 78.0f);
				RenderSystem.setShaderFogStart(end * 0.22f);
				RenderSystem.setShaderFogEnd(end);
				return;
			}
		}
		// Hephaestus-IV volcanic ash haze
		if (mc.level.dimension().location().getPath().equals("hephaestus_iv")) {
			float end = Math.min(farPlaneDistance, 88.0f);
			RenderSystem.setShaderFogStart(end * 0.20f);
			RenderSystem.setShaderFogEnd(end);
		}
	}
}
