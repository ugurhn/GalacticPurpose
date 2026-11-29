package com.galacticpurpose.client.hud;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.ship.StarshipFlightPhysics;
import com.galacticpurpose.terraforming.MarsMagnetosphereRules;
import com.galacticpurpose.terraforming.MarsProgressSnapshot;
import com.galacticpurpose.terraforming.SolarStormPhase;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders live Mars Terraforming Index, Magnetosphere Dipole Tower grid status, Red Giant telemetry,
 * shelter seal status, status-effect-safe positioning (never hidden behind potion icons!),
 * feathered CME vignettes, AND cinematic Planetary Stage Transition Fades!
 */
public final class MarsHudOverlay {
	private static final ResourceLocation STORM_VIGNETTE = GalacticPurpose.id("textures/misc/storm_vignette.png");

	private MarsHudOverlay() {
	}

	/**
	 * Computes the exact bottom Y pixel of the Mars HUD panel (or 0 when hidden/not on Mars)
	 * so right-side panels like the Starship Flight Computer never overlap Red Giant storm lines!
	 */
	public static int computeCurrentBottomY(Minecraft mc) {
		if (mc == null || mc.options.hideGui || mc.player == null || !ClientMarsState.isActiveInDimension()) {
			return 0;
		}
		MarsProgressSnapshot snap = ClientMarsState.snapshot();
		int lineCount = 2; // header + metrics
		if (snap.breathable() || snap.floraReady() || snap.liquidWaterReady()) {
			lineCount++;
		}
		lineCount++; // magnetosphere
		int mask = ClientMarsState.getMagnetosphereMask();
		int activeTowers = MarsMagnetosphereRules.activeTowerCount(mask);
		if (activeTowers < MarsMagnetosphereRules.SECTOR_COUNT
			&& MarsMagnetosphereRules.nearestMissingSector(mask, mc.player.getX(), mc.player.getZ()) >= 0) {
			lineCount++;
		}
		if (ClientMarsState.isRedGiantActive()) {
			lineCount += ClientMarsState.isMagnetoShielded() ? 1 : 2;
		}
		int height = 6 + lineCount * 11;
		int y = 8 + computeStatusEffectOffsetY(mc);
		return y + height;
	}

	public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options.hideGui || mc.player == null || !ClientMarsState.isActiveInDimension()) {
			return;
		}

		renderSolarStormVignette(graphics, mc);

		MarsProgressSnapshot snap = ClientMarsState.snapshot();
		List<Component> lines = new ArrayList<>();
		List<Integer> colors = new ArrayList<>();

		lines.add(Component.translatable(
			"hud.galacticpurpose.mars_header",
			Math.round(snap.terraformingIndex())
		));
		colors.add(ClientMarsState.isRedGiantActive() ? 0xFF8844 : 0x66D9FF);

		lines.add(Component.translatable(
			"hud.galacticpurpose.mars_metrics",
			formatTenthsFloor(snap.heatPercent()),
			formatTenthsFloor(snap.pressurePercent()),
			formatTenthsFloor(snap.oxygenPercent())
		));
		colors.add(0xE2E8F0);

		if (snap.breathable() || snap.floraReady() || snap.liquidWaterReady()) {
			String stageKey = snap.breathable()
				? "hud.galacticpurpose.stage_breathable"
				: (snap.floraReady() ? "hud.galacticpurpose.stage_flora" : "hud.galacticpurpose.stage_water");
			lines.add(Component.translatable(stageKey));
			colors.add(snap.breathable() ? 0x55FF88 : 0x66E3B4);
		}

		int mask = ClientMarsState.getMagnetosphereMask();
		int activeTowers = MarsMagnetosphereRules.activeTowerCount(mask);
		int shieldPct = Math.round(MarsMagnetosphereRules.magneticShieldFraction(mask) * 100.0f);
		lines.add(Component.translatable("hud.galacticpurpose.mars_magnetosphere", activeTowers, shieldPct));
		colors.add(activeTowers >= 6 ? 0x4ADE80 : 0x38BDF8);

		if (activeTowers < MarsMagnetosphereRules.SECTOR_COUNT) {
			int nextSector = MarsMagnetosphereRules.nearestMissingSector(mask, mc.player.getX(), mc.player.getZ());
			if (nextSector >= 0) {
				int tx = MarsMagnetosphereRules.SECTOR_COORDS[nextSector][0];
				int tz = MarsMagnetosphereRules.SECTOR_COORDS[nextSector][1];
				int dist = (int) Math.round(Math.hypot(tx - mc.player.getX(), tz - mc.player.getZ()));
				String dir = StarshipFlightPhysics.computeCompassBearing(tx - mc.player.getX(), tz - mc.player.getZ());
				lines.add(Component.translatable("hud.galacticpurpose.mars_next_tower", nextSector + 1, dist, dir));
				colors.add(0xFACC15);
			}
		}

		if (ClientMarsState.isRedGiantActive()) {
			SolarStormPhase storm = ClientMarsState.getStormPhase();
			boolean shielded = ClientMarsState.isMagnetoShielded();
			int secs = ClientMarsState.getStormTimerSeconds();
			String timer = String.format("%02d:%02d", secs / 60, secs % 60);
			if (shielded) {
				lines.add(Component.translatable("hud.galacticpurpose.magneto_shield_active"));
				colors.add(0x38BDF8);
			} else {
				String key = storm == SolarStormPhase.ACTIVE
					? "hud.galacticpurpose.storm_active"
					: "hud.galacticpurpose.storm_timer";
				lines.add(Component.translatable(key, timer));
				colors.add(storm.accentRgb());

				float leak = ClientMarsState.getShelterLeakPercent();
				if (leak <= 0.05f) {
					lines.add(Component.translatable("hud.galacticpurpose.shelter_sealed"));
					colors.add(0x55FF88);
				} else if (leak < 99.5f) {
					lines.add(Component.translatable("hud.galacticpurpose.shelter_leaky", Math.max(1, Math.round(leak))));
					colors.add(0xFFAA33);
				} else {
					lines.add(Component.translatable("hud.galacticpurpose.shelter_exposed"));
					colors.add(0xFF5555);
				}
			}
		}

		// Shift Mars HUD below active vanilla potion/status effect icons in top-right corner!
		int effectOffsetY = computeStatusEffectOffsetY(mc);

		Font font = mc.font;
		int maxWidth = 0;
		for (Component line : lines) {
			maxWidth = Math.max(maxWidth, font.width(line));
		}
		int width = maxWidth + 12;
		int height = 6 + lines.size() * 11;
		int x = graphics.guiWidth() - width - 8;
		int y = 8 + effectOffsetY;

		int borderColor = (ClientMarsState.getStormPhase() == SolarStormPhase.ACTIVE && !ClientMarsState.isMagnetoShielded())
			? 0xFFFF3333
			: (ClientMarsState.isMagnetoShielded() ? 0xFF38BDF8 : (ClientMarsState.isRedGiantActive() ? 0xFFFF7733 : 0xFF33B5E5));

		graphics.fill(x, y, x + width, y + height, 0xC40B0F17);
		graphics.renderOutline(x, y, width, height, borderColor);
		for (int i = 0; i < lines.size(); i++) {
			graphics.drawString(font, lines.get(i), x + 6, y + 4 + i * 11, colors.get(i), true);
		}

		renderStageTransitionFade(graphics, mc);
	}

	private static int computeStatusEffectOffsetY(Minecraft mc) {
		if (mc.player == null) {
			return 0;
		}
		boolean hasBeneficial = false;
		boolean hasHarmful = false;
		for (MobEffectInstance inst : mc.player.getActiveEffects()) {
			if (!inst.showIcon()) {
				continue;
			}
			if (inst.getEffect().value().isBeneficial()) {
				hasBeneficial = true;
			} else {
				hasHarmful = true;
			}
		}
		if (hasHarmful) {
			return 54;
		}
		return hasBeneficial ? 28 : 0;
	}

	private static void renderStageTransitionFade(GuiGraphics graphics, Minecraft mc) {
		float alpha = ClientMarsState.stageFadeAlpha();
		if (alpha <= 0.01f) {
			return;
		}
		int w = graphics.guiWidth();
		int h = graphics.guiHeight();
		int bgAlpha = Math.round(alpha * 255.0f);
		graphics.fill(0, 0, w, h, (bgAlpha << 24) | 0x050912);

		int textAlpha = Math.max(8, Math.round(alpha * 255.0f));
		int titleCol = (textAlpha << 24) | 0x38BDF8;
		int subCol = (textAlpha << 24) | 0xE2E8F0;
		String title = Component.translatable(ClientMarsState.stageTitleKey()).getString();
		String sub = Component.translatable(ClientMarsState.stageSubtitleKey()).getString();

		graphics.pose().pushPose();
		graphics.pose().translate(w / 2.0f, h / 2.0f - 16.0f, 0.0f);
		graphics.pose().scale(1.65f, 1.65f, 1.0f);
		graphics.drawCenteredString(mc.font, title, 0, 0, titleCol);
		graphics.pose().popPose();
		graphics.drawCenteredString(mc.font, sub, w / 2, h / 2 + 8, subCol);
	}

	private static String formatTenthsFloor(float value) {
		double clamped = Math.max(0.0, Math.min(100.0, value));
		double floored = Math.floor(clamped * 10.0 + 1.0e-5) / 10.0;
		return String.format("%.1f", floored);
	}

	private static void renderSolarStormVignette(GuiGraphics graphics, Minecraft mc) {
		float stormStrength = ClientMarsState.smoothStormIntensity();
		if (stormStrength <= 0.01f) {
			return;
		}
		int w = graphics.guiWidth();
		int h = graphics.guiHeight();
		float t = (mc.level != null ? mc.level.getGameTime() : 0L) * 0.18f;
		float pulse = 0.5f + 0.5f * Mth.sin(t);
		float leak = Mth.clamp(ClientMarsState.getShelterLeakPercent() / 100.0f, 0.0f, 1.0f);

		float alpha = Mth.clamp(stormStrength * (0.34f + 0.40f * pulse) * (0.28f + 0.72f * leak), 0.0f, 0.85f);

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShaderColor(
			1.0f,
			Mth.lerp(stormStrength, 0.68f, 0.42f),
			Mth.lerp(stormStrength, 0.25f, 0.18f),
			alpha
		);
		graphics.blit(STORM_VIGNETTE, 0, 0, 0.0f, 0.0f, w, h, w, h);
		RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
		RenderSystem.disableBlend();
	}
}
