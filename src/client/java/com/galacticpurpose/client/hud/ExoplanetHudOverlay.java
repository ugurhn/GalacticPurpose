package com.galacticpurpose.client.hud;

import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.exoplanet.ExoplanetLandmarkBuilder;
import com.galacticpurpose.ship.StarshipFlightPhysics;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Renders exoplanet temperature, dynamic tidal gravity, Erebus elevation, suit status,
 * Landmark Signal Compass, AND a live Horizon Lander Ship Beacon so players never lose their ship!
 */
public final class ExoplanetHudOverlay {
	private static int lastRenderedBottomY = 46;

	private ExoplanetHudOverlay() {
	}

	public static int lastRenderedBottomY() {
		return lastRenderedBottomY;
	}

	public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options.hideGui || mc.player == null || mc.level == null) {
			return;
		}
		ExoplanetRoute route = ClientExoplanetState.isActiveInDimension()
			? ClientExoplanetState.route()
			: ExoplanetRoute.fromDimensionId(mc.level.dimension().location());
		if (route == null) {
			return;
		}

		boolean hazardous = ClientExoplanetState.isHazardous();
		int accent = hazardous ? 0xFF4D4D : route.accentRgb();

		float bhElev = ClientExoplanetState.blackHoleElevation();
		String bhIcon = bhElev > 0.25f ? "▲" : (bhElev < -0.25f ? "▼" : "•");

		boolean inShipCabin = mc.player.getVehicle() instanceof InterstellarShipEntity;
		// Sitting inside a landed ship on an exoplanet still experiences real planetary gravity (Zero-G is ONLY in deep-space orbit!)
		float shownG = ClientExoplanetState.effectiveG();
		String gSuffix = bhIcon;
		Component line1 = Component.translatable(
			"hud.galacticpurpose.exoplanet_header",
			Component.translatable(route.translationKey()),
			String.format("%.2fg %s", shownG, gSuffix)
		);
		Component line2 = Component.translatable(
			"hud.galacticpurpose.exoplanet_detail",
			ClientExoplanetState.ambientCelsius(),
			ClientExoplanetState.pressureAtm(),
			Component.translatable(ClientExoplanetState.statusKey())
		);

		double dx = ExoplanetLandmarkBuilder.LANDMARK_X - mc.player.getX();
		double dz = ExoplanetLandmarkBuilder.LANDMARK_Z - mc.player.getZ();
		int dist = (int) Math.round(Math.hypot(dx, dz));
		String dir = StarshipFlightPhysics.computeCompassBearing(dx, dz);
		Component line3 = dist <= 14
			? Component.translatable("hud.galacticpurpose.landmark_at_site", Component.translatable(route.landmarkNameKey()))
			: Component.translatable("hud.galacticpurpose.landmark_signal", Component.translatable(route.landmarkNameKey()), dist, dir);

		Component line4 = null;
		if (!inShipCabin) {
			List<InterstellarShipEntity> ships = mc.level.getEntitiesOfClass(
				InterstellarShipEntity.class,
				new AABB(mc.player.blockPosition()).inflate(384.0)
			);
			InterstellarShipEntity nearest = null;
			double bestSq = Double.MAX_VALUE;
			for (InterstellarShipEntity s : ships) {
				double d2 = s.distanceToSqr(mc.player);
				if (d2 < bestSq) {
					bestSq = d2;
					nearest = s;
				}
			}
			if (nearest != null) {
				double sdx = nearest.getX() - mc.player.getX();
				double sdz = nearest.getZ() - mc.player.getZ();
				int sDist = (int) Math.round(Math.hypot(sdx, sdz));
				String sDir = StarshipFlightPhysics.computeCompassBearing(sdx, sdz);
				line4 = Component.translatable("hud.galacticpurpose.ship_beacon", sDist, sDir);
			}
		}

		Font font = mc.font;
		int width = Math.max(Math.max(font.width(line1), font.width(line2)), font.width(line3));
		if (line4 != null) {
			width = Math.max(width, font.width(line4));
		}
		width += 14;
		int height = line4 != null ? 49 : 38;
		int x = 8;
		int y = 8;
		lastRenderedBottomY = y + height;

		graphics.fill(x, y, x + width, y + height, 0xC40B0F17);
		graphics.renderOutline(x, y, width, height, 0xFF000000 | accent);
		graphics.drawString(font, line1, x + 6, y + 4, route.accentRgb(), true);
		graphics.drawString(font, line2, x + 6, y + 15, hazardous ? 0xFFD5D5 : 0xE2E8F0, true);
		graphics.drawString(font, line3, x + 6, y + 26, 0xFFFACC15, true);
		if (line4 != null) {
			graphics.drawString(font, line4, x + 6, y + 37, 0xFF38BDF8, true);
		}
	}
}
