package com.galacticpurpose.client.mixin;

import com.galacticpurpose.client.hud.ClientClimateState;
import com.galacticpurpose.client.hud.ClientMarsState;
import com.galacticpurpose.client.hud.ClientStellarState;
import com.galacticpurpose.climate.CollapsePhase;
import com.galacticpurpose.stellar.NewStarSpectrum;
import com.galacticpurpose.stellar.StellarStage;
import com.galacticpurpose.terraforming.SolarStormPhase;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Expands and reddens the Sun during Overworld solar collapse and Mars' Red Giant / CME Solar Storm phases,
 * drawing an additive multi-ring crimson plasma corona & flare prominence halo around the enlarged star.
 */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@Shadow
	private ClientLevel level;

	@ModifyConstant(method = "renderSky", constant = @Constant(floatValue = 30.0F))
	private float galacticpurpose$scaleSolarRadius(float baseSunSize) {
		boolean inSolarSystem = ClientClimateState.isActiveInDimension() || ClientMarsState.isActiveInDimension();
		StellarStage stellarStage = ClientStellarState.stage();
		if (inSolarSystem && stellarStage == StellarStage.SOLAR_VOIDED_DARKNESS) {
			return 0.0F;
		}
		if (inSolarSystem && stellarStage.hasNewStar()) {
			return ClientMarsState.isActiveInDimension() ? 22.0F : baseSunSize * 1.15F;
		}
		float time = galacticpurpose$elapsedSeconds();
		if (ClientMarsState.isActiveInDimension()) {
			if (!ClientMarsState.isRedGiantActive()) {
				return 21.0F; // Distant faint sun before Red Giant expansion
			}
			float stormBlend = ClientMarsState.smoothStormIntensity();
			float pulse = (2.5F + 3.5F * stormBlend) * Mth.sin(time * (0.85F + 2.4F * stormBlend));
			return Mth.lerp(stormBlend, 114.0F, 130.0F) + pulse;
		}
		if (ClientClimateState.isActiveInDimension()) {
			CollapsePhase phase = ClientClimateState.getPhase();
			if (phase.ordinal() >= CollapsePhase.WARNING.ordinal()) {
				float sev = Mth.clamp(ClientClimateState.getSeverity(), 0.0F, 1.0F);
				float factor = phase == CollapsePhase.TERMINAL
					? 2.85F
					: (phase == CollapsePhase.CRITICAL ? 1.55F + 1.15F * sev : 1.18F + 0.35F * sev);
				return baseSunSize * factor;
			}
		}
		return baseSunSize;
	}

	@Inject(
		method = "renderSky",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V",
			ordinal = 0
		)
	)
	private void galacticpurpose$renderRedGiantCoronaAndTintSun(
		Matrix4f viewMatrix,
		Matrix4f projectionMatrix,
		float partialTick,
		Camera camera,
		boolean isFoggy,
		Runnable skyFogSetup,
		CallbackInfo ci
	) {
		if (this.level == null) {
			return;
		}
		boolean inSolarSystem = ClientClimateState.isActiveInDimension() || ClientMarsState.isActiveInDimension();
		StellarStage stellarStage = ClientStellarState.stage();
		float rainAlpha = 1.0F - this.level.getRainLevel(partialTick);
		if (inSolarSystem && stellarStage == StellarStage.SOLAR_VOIDED_DARKNESS) {
			RenderSystem.setShaderColor(0.0F, 0.0F, 0.0F, 0.0F);
			return;
		}
		if (inSolarSystem && stellarStage.hasNewStar()) {
			NewStarSpectrum spectrum = ClientStellarState.spectrum();
			float sunRadius = galacticpurpose$scaleSolarRadius(30.0F);
			Matrix4f sunMat = new Matrix4f(viewMatrix);
			sunMat.rotate(Axis.YP.rotationDegrees(-90.0F));
			sunMat.rotate(Axis.XP.rotationDegrees(this.level.getTimeOfDay(partialTick) * 360.0F));
			int coronaRgb = spectrum.coronaRgb();
			float hr = ((coronaRgb >> 16) & 0xFF) / 255.0F;
			float hg = ((coronaRgb >> 8) & 0xFF) / 255.0F;
			float hb = (coronaRgb & 0xFF) / 255.0F;
			Tesselator tess = Tesselator.getInstance();
			RenderSystem.setShader(GameRenderer::getPositionColorShader);
			galacticpurpose$drawRadialDisc(tess, sunMat, sunRadius * 1.95F, hr, hg, hb, 0.48F * rainAlpha, 32);
			RenderSystem.setShader(GameRenderer::getPositionTexShader);
			RenderSystem.setShaderColor(spectrum.skyTintR(), spectrum.skyTintG(), spectrum.skyTintB(), rainAlpha);
			return;
		}
		float redFactor = galacticpurpose$computeRedGiantFactor();
		if (redFactor <= 0.01F) {
			return;
		}
		float stormBlend = ClientMarsState.isActiveInDimension() && ClientMarsState.isRedGiantActive()
			? ClientMarsState.smoothStormIntensity()
			: 0.0F;
		float sunRadius = galacticpurpose$scaleSolarRadius(30.0F);
		float time = galacticpurpose$elapsedSeconds();

		// Build exact Sun orientation matrix matching LevelRenderer.renderSky
		Matrix4f sunMat = new Matrix4f(viewMatrix);
		sunMat.rotate(Axis.YP.rotationDegrees(-90.0F));
		sunMat.rotate(Axis.XP.rotationDegrees(this.level.getTimeOfDay(partialTick) * 360.0F));

		Tesselator tess = Tesselator.getInstance();
		RenderSystem.setShader(GameRenderer::getPositionColorShader);

		// Soft multi-layered deep crimson corona & boiling orange photosphere bloom (no jagged triangles!)
		float outerR = sunRadius * Mth.lerp(stormBlend, 1.85F, 2.25F);
		float midR = sunRadius * Mth.lerp(stormBlend, 1.38F, 1.65F);
		float innerR = sunRadius * Mth.lerp(stormBlend, 1.08F, 1.24F);
		float outerAlpha = Mth.clamp((0.44F * redFactor + 0.24F * stormBlend) * rainAlpha, 0.0F, 0.85F);
		float midAlpha = Mth.clamp((0.55F * redFactor + 0.22F * stormBlend) * rainAlpha, 0.0F, 0.90F);
		float innerAlpha = Mth.clamp((0.72F * redFactor + 0.20F * stormBlend) * rainAlpha, 0.0F, 0.95F);

		galacticpurpose$drawRadialDisc(tess, sunMat, outerR, 1.0F, 0.14F, 0.03F, outerAlpha, 48);
		galacticpurpose$drawRadialDisc(tess, sunMat, midR, 1.0F, 0.28F, 0.06F, midAlpha, 40);
		galacticpurpose$drawRadialDisc(tess, sunMat, innerR, 1.0F, Mth.lerp(stormBlend, 0.28F, 0.44F), 0.08F, innerAlpha, 36);
		if (stormBlend > 0.03F) {
			galacticpurpose$drawStormFlareRays(tess, sunMat, sunRadius * Mth.lerp(stormBlend, 1.45F, 2.15F), time, rainAlpha * stormBlend);
		}

		// Restore PositionTexShader & tint vanilla's scaled Sun disc deep crimson-orange
		RenderSystem.setShader(GameRenderer::getPositionTexShader);
		float green = Mth.lerp(redFactor, 1.0F, Mth.lerp(stormBlend, 0.22F, 0.36F));
		float blue = Mth.lerp(redFactor, 1.0F, Mth.lerp(stormBlend, 0.06F, 0.12F));
		RenderSystem.setShaderColor(1.0F, green, blue, rainAlpha);
	}

	@Inject(
		method = "renderSky",
		at = @At(
			value = "INVOKE",
			target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V",
			ordinal = 1
		)
	)
	private void galacticpurpose$restoreMoonTint(
		Matrix4f viewMatrix,
		Matrix4f projectionMatrix,
		float partialTick,
		Camera camera,
		boolean isFoggy,
		Runnable skyFogSetup,
		CallbackInfo ci
	) {
		if (this.level != null) {
			boolean inSolarSystem = ClientClimateState.isActiveInDimension() || ClientMarsState.isActiveInDimension();
			if (inSolarSystem && ClientStellarState.stage() == StellarStage.SOLAR_VOIDED_DARKNESS) {
				// Without a Sun, the Moon has no reflected sunlight -> near-invisible dark silhouette!
				RenderSystem.setShaderColor(0.08F, 0.08F, 0.12F, 0.20F);
				return;
			}
			float rainAlpha = 1.0F - this.level.getRainLevel(partialTick);
			RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, rainAlpha);
		}
	}

	@Unique
	private static float galacticpurpose$elapsedSeconds() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null ? mc.level.getGameTime() * 0.05F : 0.0F;
	}

	@Unique
	private static float galacticpurpose$computeRedGiantFactor() {
		StellarStage stage = ClientStellarState.stage();
		if (stage == StellarStage.SOLAR_VOIDED_DARKNESS || stage.hasNewStar()) {
			return 0.0F;
		}
		if (ClientMarsState.isActiveInDimension()) {
			return ClientMarsState.isRedGiantActive() ? 1.0F : 0.0F;
		}
		if (ClientClimateState.isActiveInDimension()) {
			CollapsePhase phase = ClientClimateState.getPhase();
			if (phase == CollapsePhase.WARNING) {
				return 0.35F;
			}
			if (phase == CollapsePhase.CRITICAL) {
				return 0.55F + 0.35F * Mth.clamp(ClientClimateState.getSeverity(), 0.0F, 1.0F);
			}
			if (phase == CollapsePhase.TERMINAL) {
				return 1.0F;
			}
		}
		return 0.0F;
	}

	@Unique
	private static void galacticpurpose$drawRadialDisc(
		Tesselator tess,
		Matrix4f mat,
		float radius,
		float r,
		float g,
		float b,
		float centerAlpha,
		int segments
	) {
		BufferBuilder bb = tess.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
		bb.addVertex(mat, 0.0F, 100.0F, 0.0F).setColor(r, g, b, centerAlpha);
		for (int i = 0; i <= segments; i++) {
			double a = (i / (double) segments) * Math.PI * 2.0;
			float vx = (float) (Math.cos(a) * radius);
			float vz = (float) (Math.sin(a) * radius);
			bb.addVertex(mat, vx, 100.0F, vz).setColor(r, g * 0.5F, b * 0.4F, 0.0F);
		}
		BufferUploader.drawWithShader(bb.buildOrThrow());
	}

	@Unique
	private static void galacticpurpose$drawStormFlareRays(
		Tesselator tess,
		Matrix4f mat,
		float maxRadius,
		float time,
		float intensityAlpha
	) {
		// Smooth wavy solar prominence halo (zero sharp triangle spikes!)
		int segments = 64;
		float innerR = maxRadius * 0.44F;
		BufferBuilder bb = tess.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
		for (int i = 0; i <= segments; i++) {
			float angle = (float) (i * (Math.PI * 2.0 / segments));
			float wave = 0.78F
				+ 0.14F * Mth.sin(angle * 5.0F + time * 1.15F)
				+ 0.08F * Mth.cos(angle * 9.0F - time * 1.85F);
			float outerR = maxRadius * wave;
			float c = Mth.cos(angle);
			float s = Mth.sin(angle);
			float a = Mth.clamp(0.32F * intensityAlpha, 0.0F, 0.45F);
			bb.addVertex(mat, c * innerR, 100.0F, s * innerR).setColor(1.0F, 0.44F, 0.10F, a);
			bb.addVertex(mat, c * outerR, 100.0F, s * outerR).setColor(1.0F, 0.18F, 0.04F, 0.0F);
		}
		BufferUploader.drawWithShader(bb.buildOrThrow());
	}
}
