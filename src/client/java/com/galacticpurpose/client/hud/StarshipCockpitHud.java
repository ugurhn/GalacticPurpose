package com.galacticpurpose.client.hud;

import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.entity.StarshipSeatEntity;
import com.galacticpurpose.network.StarshipActionPayload;
import com.galacticpurpose.network.StarshipInputPayload;
import com.galacticpurpose.ship.StarshipFlightPhysics;
import com.galacticpurpose.ship.StarshipManualFlightPhysics;
import com.galacticpurpose.wormhole.WormholeLinkCalculator;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Renders the Horizon Lander Flight Telemetry HUD, 10-second Launch Countdown Banner,
 * 95-second Guided Deep-Space Cruise Bridge HUD, AND a clear Right-Side Mission Flight Computer panel
 * explaining what is happening right now and what the pilot should do next!
 * Automatically switches camera to 3rd-person (TPS) while seated in the Horizon Lander and restores 1st-person on exit!
 */
public final class StarshipCockpitHud {
	private static KeyMapping keyShipAction;
	private static KeyMapping keyShipVector;
	private static KeyMapping keyShipGear;
	private static KeyMapping keyShipCutThrottle;
	private static KeyMapping keyShipHover;
	private static KeyMapping keyOpenBackpack;
	private static boolean prevKeyG = false;
	private static boolean prevKeyI = false;
	private static boolean prevKeyV = false;
	private static boolean prevKeyL = false;
	private static boolean prevKeyX = false;
	private static boolean prevKeyR = false;
	private static boolean wasRidingShip = false;
	private static boolean trackingManualYaw = false;
	private static float prevManualShipYaw = 0.0f;
	private static CameraType cameraBeforeBoarding = CameraType.FIRST_PERSON;

	private StarshipCockpitHud() {
	}

	public static void registerKeyBindings() {
		keyShipAction = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.galacticpurpose.ship_action",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_G,
			"key.categories.galacticpurpose"
		));
		keyShipVector = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.galacticpurpose.ship_vector",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_V,
			"key.categories.galacticpurpose"
		));
		keyShipGear = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.galacticpurpose.ship_gear",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_L,
			"key.categories.galacticpurpose"
		));
		keyShipCutThrottle = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.galacticpurpose.ship_cut_throttle",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_X,
			"key.categories.galacticpurpose"
		));
		keyShipHover = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.galacticpurpose.ship_hover",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_R,
			"key.categories.galacticpurpose"
		));
		keyOpenBackpack = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.galacticpurpose.open_backpack",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_B,
			"key.categories.galacticpurpose"
		));
	}

	public static void tickInput(Minecraft mc) {
		if (mc.player == null) {
			wasRidingShip = false;
			trackingManualYaw = false;
			prevKeyG = false;
			prevKeyI = false;
			prevKeyV = false;
			prevKeyL = false;
			prevKeyX = false;
			prevKeyR = false;
			return;
		}

		// Automatic 3rd-person camera switch on Horizon Lander boarding, restoring cleanly when dismounting or walking in cabin!
		boolean ridingShipNow = mc.player.getVehicle() instanceof InterstellarShipEntity;
		if (ridingShipNow && !wasRidingShip) {
			cameraBeforeBoarding = mc.options.getCameraType();
			if (cameraBeforeBoarding == CameraType.FIRST_PERSON) {
				mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			}
		} else if (!ridingShipNow && wasRidingShip) {
			mc.options.setCameraType(cameraBeforeBoarding);
		}
		wasRidingShip = ridingShipNow;

		// Smoothly carry player view yaw along curved banked turns while keeping 100% free mouse look!
		if (mc.player.getVehicle() instanceof InterstellarShipEntity ship
			&& ship.shipMode() == InterstellarShipEntity.MODE_MANUAL_FLIGHT) {
			float curYaw = ship.getYRot();
			if (trackingManualYaw) {
				float dYaw = Mth.wrapDegrees(curYaw - prevManualShipYaw);
				if (Math.abs(dYaw) > 0.001f && Math.abs(dYaw) < 45.0f) {
					mc.player.setYRot(mc.player.getYRot() + dYaw);
					mc.player.yRotO += dYaw;
				}
			}
			prevManualShipYaw = curYaw;
			trackingManualYaw = true;
		} else {
			trackingManualYaw = false;
		}

		if (mc.screen != null) {
			prevKeyG = false;
			prevKeyI = false;
			prevKeyV = false;
			prevKeyL = false;
			prevKeyX = false;
			prevKeyR = false;
			consumeMapping(keyShipAction);
			consumeMapping(keyShipVector);
			consumeMapping(keyShipGear);
			consumeMapping(keyShipCutThrottle);
			consumeMapping(keyShipHover);
			consumeMapping(keyOpenBackpack);
			return;
		}
		if (consumeMapping(keyOpenBackpack)) {
			ClientPlayNetworking.send(com.galacticpurpose.network.OpenBackpackPayload.INSTANCE);
		}
		long win = mc.getWindow().getWindow();
		boolean keySpace = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_SPACE);
		boolean keyCtrl = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_LEFT_CONTROL);
		boolean keyW = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_W);
		boolean keyS = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_S);
		boolean keyA = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_A);
		boolean keyD = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_D);
		boolean keyQ = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_Q);
		boolean keyE = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_E);
		boolean keyGDown = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_G);
		boolean keyI = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_I);
		boolean keyVDown = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_V);
		boolean keyLDown = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_L);
		boolean keyXDown = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_X);
		boolean keyRDown = InputConstants.isKeyDown(win, GLFW.GLFW_KEY_R);

		boolean clickedG = consumeMapping(keyShipAction) || (keyGDown && !prevKeyG);
		boolean clickedV = consumeMapping(keyShipVector) || (keyVDown && !prevKeyV);
		boolean clickedL = consumeMapping(keyShipGear) || (keyLDown && !prevKeyL);
		boolean clickedX = consumeMapping(keyShipCutThrottle) || (keyXDown && !prevKeyX);
		boolean clickedR = consumeMapping(keyShipHover) || (keyRDown && !prevKeyR);

		if (ClientOrbitalTransitState.inTransit()) {
			if (clickedG) {
				ClientPlayNetworking.send(new StarshipActionPayload(StarshipActionPayload.ACTION_ENGAGE_AUTO_LAND_OR_ENTER));
			}
		} else if (mc.player.getVehicle() instanceof InterstellarShipEntity ship) {
			boolean isPilot = ship.getFirstPassenger() == mc.player;
			int mode = ship.shipMode();
			if (keyI && !prevKeyI) {
				ClientPlayNetworking.send(new StarshipActionPayload(StarshipActionPayload.ACTION_OPEN_CARGO));
			}
			if (isPilot) {
				if (clickedG) {
					if (mode == InterstellarShipEntity.MODE_PARKED) {
						ClientPlayNetworking.send(new StarshipActionPayload(StarshipActionPayload.ACTION_IGNITE_ORBITAL_LAUNCH));
					} else if (mode == InterstellarShipEntity.MODE_MANUAL_FLIGHT) {
						ClientPlayNetworking.send(new StarshipActionPayload(StarshipActionPayload.ACTION_ENGAGE_MANUAL_AUTO_LAND));
					}
				}
				if (clickedV && (mode == InterstellarShipEntity.MODE_MANUAL_FLIGHT || mode == InterstellarShipEntity.MODE_PARKED)) {
					ClientPlayNetworking.send(new StarshipActionPayload(StarshipActionPayload.ACTION_TOGGLE_VECTOR_MODE));
				}
				if (clickedR && mode == InterstellarShipEntity.MODE_MANUAL_FLIGHT) {
					ClientPlayNetworking.send(new StarshipActionPayload(StarshipActionPayload.ACTION_TOGGLE_HOVER_MODE));
				}
				if (clickedL && (mode == InterstellarShipEntity.MODE_MANUAL_FLIGHT || mode == InterstellarShipEntity.MODE_PARKED)) {
					ClientPlayNetworking.send(new StarshipActionPayload(StarshipActionPayload.ACTION_TOGGLE_LANDING_GEAR));
				}
				if (clickedX && mode == InterstellarShipEntity.MODE_MANUAL_FLIGHT) {
					ClientPlayNetworking.send(new StarshipActionPayload(StarshipActionPayload.ACTION_CUT_THROTTLE));
				}

				// Send continuous physical flight control inputs during Manual Flight (or when opening throttle from PARKED!)
				float pitchIn = (keyS ? 1.0f : 0.0f) - (keyW ? 1.0f : 0.0f);
				float rollIn = (keyD ? 1.0f : 0.0f) - (keyA ? 1.0f : 0.0f);
				float yawRcsIn = (keyE ? 1.0f : 0.0f) - (keyQ ? 1.0f : 0.0f);
				float thrDelta = (keySpace ? 1.0f : 0.0f) - (keyCtrl ? 1.0f : 0.0f);
				if (mode == InterstellarShipEntity.MODE_MANUAL_FLIGHT || (mode == InterstellarShipEntity.MODE_PARKED && thrDelta > 0.1f)) {
					ClientPlayNetworking.send(new StarshipInputPayload(pitchIn, rollIn, yawRcsIn, thrDelta));
				}
			}
		}

		prevKeyG = keyGDown;
		prevKeyI = keyI;
		prevKeyV = keyVDown;
		prevKeyL = keyLDown;
		prevKeyX = keyXDown;
		prevKeyR = keyRDown;
	}

	private static boolean consumeMapping(KeyMapping mapping) {
		boolean clicked = false;
		if (mapping != null) {
			while (mapping.consumeClick()) {
				clicked = true;
			}
		}
		return clicked;
	}

	public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui) {
			return;
		}
		int sw = mc.getWindow().getGuiScaledWidth();
		int sh = mc.getWindow().getGuiScaledHeight();

		if (ClientOrbitalTransitState.inTransit()) {
			renderOrbitalBridgeHud(mc, g, sw, sh);
			renderTransitFadeOverlay(g, sw, sh);
			return;
		}
		if (mc.player.getVehicle() instanceof InterstellarShipEntity ship) {
			renderCockpitHud(mc, g, ship, sw, sh);
		}
		renderTransitFadeOverlay(g, sw, sh);
	}

	private static void renderTransitFadeOverlay(GuiGraphics g, int sw, int sh) {
		com.galacticpurpose.wormhole.ExoplanetRoute route = ClientOrbitalTransitState.route();
		if (ClientOrbitalTransitState.inTransit() && ClientOrbitalTransitState.reentryActive()) {
			float e = ClientOrbitalTransitState.entryProgress();
			boolean returning = ClientOrbitalTransitState.returning();
			float glowAlpha = Mth.clamp((e - 0.05f) / 0.35f, 0.0f, 1.0f) * 0.45f;
			if (glowAlpha > 0.01f) {
				int glowRgb = returning ? 0x38BDF8 : switch (route) {
					case PELAGIA_9 -> 0x0EA5E9;
					case NYX_0 -> 0xA855F7;
					case SANCTUARY -> 0x34D399;
					default -> 0xF97316;
				};
				int aGlow = Math.round(glowAlpha * 255.0f);
				g.fill(0, 0, sw, sh, (aGlow << 24) | glowRgb);
			}
			float darkAlpha = Mth.clamp((e - 0.24f) / 0.44f, 0.0f, 1.0f);
			if (darkAlpha > 0.01f) {
				int aDark = Math.round(darkAlpha * 255.0f);
				int darkRgb = returning ? 0x050916 : switch (route) {
					case PELAGIA_9 -> 0x03111E;
					case NYX_0 -> 0x0B0516;
					case SANCTUARY -> 0x04140D;
					default -> 0x090405;
				};
				g.fill(0, 0, sw, sh, (aDark << 24) | darkRgb);
			}
			return;
		}
		float fadeOut = ClientOrbitalTransitState.postArrivalFadeOutAlpha();
		if (fadeOut > 0.01f) {
			int aDark = Math.round(fadeOut * 255.0f);
			int darkRgb = !ClientOrbitalTransitState.arrivalFadeIsWarm() ? 0x050916 : switch (route) {
				case PELAGIA_9 -> 0x03111E;
				case NYX_0 -> 0x0B0516;
				case SANCTUARY -> 0x04140D;
				default -> 0x090405;
			};
			g.fill(0, 0, sw, sh, (aDark << 24) | darkRgb);
		}
	}

	private static void renderOrbitalBridgeHud(Minecraft mc, GuiGraphics g, int sw, int sh) {
		boolean returning = ClientOrbitalTransitState.returning();
		boolean reentry = ClientOrbitalTransitState.reentryActive();
		float prog = ClientOrbitalTransitState.approachProgress();
		int phase = ClientOrbitalTransitState.cruisePhase();
		int remSec = ClientOrbitalTransitState.remainingSeconds();
		com.galacticpurpose.stellar.StellarVantageMode vantage = ClientOrbitalTransitState.vantageMode();

		if (vantage != com.galacticpurpose.stellar.StellarVantageMode.NONE) {
			boolean warping = !ClientOrbitalTransitState.arrived();
			String stationName = Component.translatable(
				vantage == com.galacticpurpose.stellar.StellarVantageMode.DEEP_VOID_VANTAGE
					? "hud.galacticpurpose.vantage_deep_void"
					: "hud.galacticpurpose.vantage_earth_orbit"
			).getString();
			boolean evActive = ClientStellarState.isEventActive();
			float evProg = ClientStellarState.eventProgress();
			String stageLabel = Component.translatable("hud.galacticpurpose.stellar_stage_" + ClientStellarState.stage().name().toLowerCase()).getString();
			String line1 = warping
				? stationName + " · WORMHOLE WARP (" + Math.max(1, ClientOrbitalTransitState.remainingSeconds()) + "s)"
				: (evActive ? stationName + " · " + Math.round(evProg * 100.0f) + "%" : stationName + " · " + stageLabel);
			String line2 = reentry
				? Component.translatable("hud.galacticpurpose.orbital_entering_banner").getString()
				: (warping
					? Component.translatable("hud.galacticpurpose.vantage_warping_hint").getString()
					: (evActive
						? Component.translatable(ClientStellarState.eventKind() == 1
							? "hud.galacticpurpose.vantage_swallow_live"
							: "hud.galacticpurpose.vantage_genesis_live").getString()
						: Component.translatable(vantage == com.galacticpurpose.stellar.StellarVantageMode.EARTH_ORBIT_GENESIS
							? "hud.galacticpurpose.vantage_earth_return_hint"
							: "hud.galacticpurpose.vantage_return_hint").getString()));
			int w = Math.max(320, Math.max(mc.font.width(line1), mc.font.width(line2)) + 24);
			int x = (sw - w) / 2;
			int y = 6;
			g.fill(x, y, x + w, y + 40, 0xD2080E1A);
			g.renderOutline(x, y, w, 40, warping ? 0xFFA855F7 : (evActive ? 0xFFF43F5E : 0xFF38BDF8));
			g.drawCenteredString(mc.font, line1, sw / 2, y + 5, 0xFF7DD3FC);
			float barRatio = reentry ? ClientOrbitalTransitState.entryProgress() : (warping ? ClientOrbitalTransitState.approachProgress() : (evActive ? evProg : 1.0f));
			int barW = w - 24;
			g.fill(x + 12, y + 17, x + 12 + barW, y + 22, 0xFF172338);
			g.fill(x + 12, y + 17, x + 12 + Math.round(barW * Mth.clamp(barRatio, 0.0f, 1.0f)), y + 22,
				warping ? 0xFFA855F7 : (evActive ? 0xFFF43F5E : 0xFF22D3EE));
			g.drawCenteredString(mc.font, line2, sw / 2, y + 26,
				warping ? 0xFFE9D5FF : (evActive ? 0xFFFDA4AF : 0xFF4ADE80));
			return;
		}

		String dest = returning
			? Component.translatable("hud.galacticpurpose.origin_wormhole").getString()
			: Component.translatable(ClientOrbitalTransitState.route().translationKey()).getString();

		String distLabel;
		if (reentry) {
			float e = ClientOrbitalTransitState.entryProgress();
			if (returning) {
				float remWh = Math.max(0.0f, 0.05f * (1.0f - e));
				distLabel = String.format("%.3f km", remWh);
			} else {
				int remKm = Math.max(0, Math.round(120.0f * (1.0f - e)));
				distLabel = remKm + " km";
			}
		} else if (returning) {
			float whKm = StarshipFlightPhysics.computeWormholeDistanceKm(prog);
			distLabel = whKm >= 10.0f ? String.format("%,d km", Math.round(whKm)) : String.format("%.2f km", whKm);
		} else {
			distLabel = String.format("%,d km", StarshipFlightPhysics.computePlanetDistanceKm(prog, true));
		}

		boolean arrived = ClientOrbitalTransitState.arrived();
		boolean seatedInChair = mc.player != null && mc.player.getVehicle() instanceof StarshipSeatEntity;
		String phaseKey = returning
			? "hud.galacticpurpose.cruise_return_phase_" + phase
			: "hud.galacticpurpose.cruise_outbound_phase_" + phase;
		String phaseLabel = Component.translatable(phaseKey).getString();

		String line1 = phaseLabel + " -> " + dest + " · " + distLabel
			+ (remSec > 0 ? " (" + remSec + "s)" : (returning ? " (APERTURE)" : " (120 km ORBIT)"));
		String line2 = reentry
			? Component.translatable(returning
				? "hud.galacticpurpose.orbital_entering_banner"
				: "hud.galacticpurpose.orbital_reentry_banner").getString()
			: (arrived
				? Component.translatable(returning
					? "hud.galacticpurpose.orbital_bridge_hint_return"
					: "hud.galacticpurpose.orbital_bridge_hint_land").getString()
				: Component.translatable("hud.galacticpurpose.orbital_wait_hint", remSec).getString());

		int w = Math.max(310, Math.max(mc.font.width(line1), mc.font.width(line2)) + 24);
		int x = (sw - w) / 2;
		int y = 6;
		int h = 42;

		g.fill(x, y, x + w, y + h, 0xD2080E1A);
		g.renderOutline(x, y, w, h, reentry ? 0xFFF97316 : (arrived ? 0xFF22C55E : 0xFF38BDF8));
		g.drawCenteredString(mc.font, line1, sw / 2, y + 5, 0xFF7DD3FC);

		int barX = x + 12;
		int barY = y + 17;
		int barW = w - 24;
		g.fill(barX, barY, barX + barW, barY + 5, 0xFF172338);
		int fillW = Math.round(barW * Mth.clamp(prog, 0.0f, 1.0f));
		g.fill(barX, barY, barX + fillW, barY + 5, reentry ? 0xFFF97316 : (arrived ? 0xFF22C55E : 0xFF38BDF8));

		g.drawCenteredString(mc.font, line2, sw / 2, y + 27,
			reentry ? 0xFFF97316 : (arrived ? 0xFF4ADE80 : 0xFFFACC15));

		// Clear Right-Side Mission Flight Computer Guidance Card!
		String statusDescKey = reentry
			? (returning ? "hud.galacticpurpose.fc_transit_entering" : "hud.galacticpurpose.fc_transit_reentry")
			: (returning ? "hud.galacticpurpose.fc_transit_return_desc" : "hud.galacticpurpose.fc_transit_outbound_desc");
		String actionTxt = reentry
			? Component.translatable("hud.galacticpurpose.fc_action_hold").getString()
			: (arrived
				? Component.translatable(returning
					? "hud.galacticpurpose.fc_action_enter_wormhole"
					: "hud.galacticpurpose.fc_action_engage_descent").getString()
				: Component.translatable("hud.galacticpurpose.fc_action_cruise_locked", remSec).getString());
		renderFlightComputerCard(
			mc, g, sw, sh,
			Component.translatable(statusDescKey).getString(),
			new String[]{
				Component.translatable("hud.galacticpurpose.fc_stat_target", dest).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_distance", distLabel).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_eta", remSec > 0 ? (remSec + "s") : "READY").getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_gravity_zero").getString(),
				Component.translatable(seatedInChair
					? "hud.galacticpurpose.fc_stat_chair_locked"
					: "hud.galacticpurpose.fc_stat_chair_hint").getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_fuel", ClientOrbitalTransitState.fuelUnits()).getString()
			},
			actionTxt,
			reentry ? 0xFFF97316 : (arrived ? 0xFF22C55E : 0xFF38BDF8)
		);
	}

	private static void renderCockpitHud(Minecraft mc, GuiGraphics g, InterstellarShipEntity ship, int sw, int sh) {
		int mode = ship.shipMode();

		if (mode == InterstellarShipEntity.MODE_ORBITAL_ASCENT) {
			StarshipFlightPhysics.AscentReading reading = StarshipFlightPhysics.computeAscentProfile(ship.syncedAscentTicks());
			int darkAlpha = Math.round(reading.skyDarkness() * 135.0f);
			if (darkAlpha > 2) {
				g.fillGradient(0, 0, sw, (sh * 2) / 3, (darkAlpha << 24) | 0x02040C, 0x0002040C);
			}
		}

		WormholeLinkCalculator.LinkStatus link = ship.syncedLinkStatus();
		boolean signalLost = link == WormholeLinkCalculator.LinkStatus.CLOSED
			|| link == WormholeLinkCalculator.LinkStatus.DESTROYED;

		String modeStr;
		String line2;
		float progressBar = -1.0f;
		int barColor = 0xFF38BDF8;
		String fcDesc;
		String fcAction;
		String[] fcStats;

		double spdMs = ship.getDeltaMovement().length() * 20.0;

		if (mode == InterstellarShipEntity.MODE_COUNTDOWN) {
			int sec = StarshipFlightPhysics.countdownSecondsRemaining(ship.syncedCountdownTicks());
			progressBar = Mth.clamp(ship.syncedCountdownTicks() / (float) StarshipFlightPhysics.COUNTDOWN_TICKS, 0.0f, 1.0f);
			barColor = sec <= 3 ? 0xFFF97316 : 0xFFFACC15;
			modeStr = Component.translatable("hud.galacticpurpose.mode_countdown", sec).getString();
			line2 = Component.translatable("hud.galacticpurpose.countdown_spool_hint").getString();
			renderCenterCountdownOverlay(mc, g, sw, sh, sec, progressBar);
			fcDesc = Component.translatable("hud.galacticpurpose.fc_ship_countdown_desc").getString();
			fcAction = Component.translatable("hud.galacticpurpose.fc_action_countdown", sec).getString();
			fcStats = new String[]{
				Component.translatable("hud.galacticpurpose.fc_stat_spool", Math.round(progressBar * 100.0f)).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_fuel", ship.fuelUnits()).getString()
			};
		} else if (mode == InterstellarShipEntity.MODE_RUNWAY_LAUNCH) {
			modeStr = Component.translatable("hud.galacticpurpose.mode_runway_launch").getString();
			line2 = Component.translatable("hud.galacticpurpose.runway_intercept_hint").getString();
			fcDesc = Component.translatable("hud.galacticpurpose.fc_ship_runway_desc").getString();
			fcAction = Component.translatable("hud.galacticpurpose.fc_action_hold").getString();
			fcStats = new String[]{
				Component.translatable("hud.galacticpurpose.fc_stat_speed", String.format("%.0f m/s", spdMs)).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_pitch", Math.round(ship.pitchDeg())).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_fuel", ship.fuelUnits()).getString()
			};
		} else if (mode == InterstellarShipEntity.MODE_ORBITAL_ASCENT) {
			StarshipFlightPhysics.AscentReading reading = StarshipFlightPhysics.computeAscentProfile(ship.syncedAscentTicks());
			progressBar = Mth.clamp(ship.syncedAscentTicks() / (float) StarshipFlightPhysics.ASCENT_DURATION_TICKS, 0.0f, 1.0f);
			barColor = reading.stageIndex() == 2 ? 0xFFA855F7 : 0xFFF97316;
			String stageTxt = Component.translatable("hud.galacticpurpose.ascent_stage_" + reading.stageIndex()).getString();
			int remSec = Math.max(0, (StarshipFlightPhysics.ASCENT_DURATION_TICKS - ship.syncedAscentTicks()) / 20);
			modeStr = stageTxt + String.format(" · %.1f / 120 km · +%d°", reading.simulatedAltitudeKm(), Math.round(ship.pitchDeg()));
			line2 = Component.translatable("hud.galacticpurpose.ascent_telemetry_hint", remSec).getString();
			fcDesc = Component.translatable("hud.galacticpurpose.fc_ship_ascent_desc").getString();
			fcAction = Component.translatable("hud.galacticpurpose.fc_action_ascent", remSec).getString();
			fcStats = new String[]{
				Component.translatable("hud.galacticpurpose.fc_stat_alt", String.format("%.1f km", reading.simulatedAltitudeKm())).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_speed", String.format("%.0f m/s", reading.forwardSpeed() * 20.0)).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_pitch", Math.round(ship.pitchDeg())).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_fuel", ship.fuelUnits()).getString()
			};
		} else if (mode == InterstellarShipEntity.MODE_AUTO_DESCENT) {
			modeStr = Component.translatable("hud.galacticpurpose.mode_auto_descent").getString() + " · " + Math.round(ship.groundAltitude()) + "m AGL";
			line2 = Component.translatable("hud.galacticpurpose.descent_telemetry_hint").getString();
			fcDesc = Component.translatable("hud.galacticpurpose.fc_ship_descent_desc").getString();
			fcAction = Component.translatable("hud.galacticpurpose.fc_action_hold").getString();
			fcStats = new String[]{
				Component.translatable("hud.galacticpurpose.fc_stat_agl", Math.round(ship.groundAltitude())).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_skids", ship.legDeploy() > 0.2f ? "DEPLOYING" : "STOWED").getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_fuel", ship.fuelUnits()).getString()
			};
		} else if (mode == InterstellarShipEntity.MODE_RELOCATING) {
			modeStr = Component.translatable("hud.galacticpurpose.mode_relocating").getString() + " · " + Math.round(ship.groundAltitude()) + "m AGL";
			line2 = Component.translatable("hud.galacticpurpose.relocating_telemetry_hint").getString();
			fcDesc = Component.translatable("hud.galacticpurpose.fc_ship_relocating_desc").getString();
			fcAction = Component.translatable("hud.galacticpurpose.fc_action_hold").getString();
			fcStats = new String[]{
				Component.translatable("hud.galacticpurpose.fc_stat_speed", String.format("%.0f m/s", spdMs)).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_agl", Math.round(ship.groundAltitude())).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_fuel", ship.fuelUnits()).getString()
			};
		} else if (mode == InterstellarShipEntity.MODE_MANUAL_FLIGHT) {
			double vSpdMs = ship.getDeltaMovement().y * 20.0;
			int thrPct = Math.round(ship.throttle() * 100.0f);
			String vecTag = ship.isHoverModeSynced() ? "HOVER" : (ship.isVtolModeSynced() ? "VTOL" : "JET");
			double burnRateTop = StarshipManualFlightPhysics.computeFuelBurnRatePerSec(ship.thrustVisual(), ship.isVtolModeSynced());
			modeStr = Component.translatable("hud.galacticpurpose.mode_manual_flight").getString()
				+ " · " + vecTag
				+ String.format(" · %.0f m/s · V/S %+.1f · %dm AGL · %d (-%.1f/s)",
					spdMs, vSpdMs, Math.round(ship.groundAltitude()), ship.fuelUnits(), burnRateTop);
			line2 = Component.translatable("hud.galacticpurpose.manual_controls_strip").getString();
			barColor = ship.isStallingSynced() || ship.isFlameoutSynced()
				? 0xFFEF4444
				: (ship.isHoverModeSynced() ? 0xFF22C55E : (ship.isVtolModeSynced() ? 0xFF38BDF8 : 0xFFF59E0B));
			var env = mc.level != null
				? StarshipManualFlightPhysics.PlanetFlightProfile.forDimension(mc.level.dimension().location())
				: StarshipManualFlightPhysics.PlanetFlightProfile.EARTH;
			int hoverPct = Mth.clamp(
				Math.round((float) ((StarshipManualFlightPhysics.BASE_GRAVITY_PER_TICK * env.gravityG())
					/ StarshipManualFlightPhysics.MAX_THRUST_ACCEL * 100.0)),
				10, 99
			);
			String atmoStr = env.atmosphereDensity() < 0.05
				? Component.translatable("hud.galacticpurpose.manual_atmo_vacuum").getString()
				: String.format("%.2fg", env.gravityG());
			fcDesc = Component.translatable("hud.galacticpurpose.fc_ship_manual_desc").getString();
			fcAction = Component.translatable(ship.hullIntegrity() < 35.0f
				? "hud.galacticpurpose.fc_action_manual_repair"
				: "hud.galacticpurpose.fc_action_manual_fly"
			).getString();
			double burnRate = StarshipManualFlightPhysics.computeFuelBurnRatePerSec(ship.thrustVisual(), ship.isVtolModeSynced());
			String burnTag = burnRate > 0.05 ? String.format(" (-%.1f/s)", burnRate) : " (0/s)";
			fcStats = new String[]{
				Component.translatable("hud.galacticpurpose.fc_stat_throttle", thrPct, hoverPct).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_vector", Math.round(ship.syncedVectorAngle()), vecTag).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_hull", Math.round(ship.hullIntegrity())).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_env", atmoStr).getString(),
				Component.translatable("hud.galacticpurpose.fc_stat_fuel", ship.fuelUnits() + burnTag).getString()
			};
		} else {
			modeStr = Component.translatable("hud.galacticpurpose.mode_parked").getString()
				+ " · Y:" + Mth.floor(ship.getY()) + " · Fuel:" + ship.fuelUnits()
				+ (ship.hullIntegrity() < 99.5f ? " · Hull:" + Math.round(ship.hullIntegrity()) + "%" : "");
			line2 = Component.translatable("hud.galacticpurpose.cockpit_controls").getString();
			boolean onOverworld = ClientClimateState.isActiveInDimension();
			boolean onMars = ClientMarsState.isActiveInDimension();
			if (onOverworld) {
				fcDesc = Component.translatable("hud.galacticpurpose.fc_ship_parked_earth").getString();
				fcStats = new String[]{
					Component.translatable("hud.galacticpurpose.fc_stat_route_mars").getString(),
					Component.translatable("hud.galacticpurpose.fc_stat_hull", Math.round(ship.hullIntegrity())).getString(),
					Component.translatable("hud.galacticpurpose.fc_stat_fuel", ship.fuelUnits()).getString()
				};
			} else if (onMars) {
				fcDesc = Component.translatable("hud.galacticpurpose.fc_ship_parked_mars").getString();
				fcStats = new String[]{
					Component.translatable("hud.galacticpurpose.fc_stat_route_mars_flex").getString(),
					Component.translatable("hud.galacticpurpose.fc_stat_hull", Math.round(ship.hullIntegrity())).getString(),
					Component.translatable("hud.galacticpurpose.fc_stat_fuel", ship.fuelUnits()).getString()
				};
			} else {
				fcDesc = Component.translatable("hud.galacticpurpose.fc_ship_parked_desc").getString();
				fcStats = new String[]{
					Component.translatable("hud.galacticpurpose.fc_stat_hull", Math.round(ship.hullIntegrity())).getString(),
					Component.translatable("hud.galacticpurpose.fc_stat_fuel", ship.fuelUnits()).getString(),
					Component.translatable("hud.galacticpurpose.fc_stat_link", link.name()).getString()
				};
			}
			fcAction = Component.translatable("hud.galacticpurpose.fc_action_launch").getString();
		}

		boolean isPilot = ship.getFirstPassenger() == mc.player;
		int crewCount = ship.getPassengers().size();
		if (crewCount > 1) {
			modeStr = modeStr + " · " + Component.translatable("hud.galacticpurpose.crew_badge", crewCount, InterstellarShipEntity.MAX_PASSENGERS).getString();
		}
		if (!isPilot && (mode == InterstellarShipEntity.MODE_PARKED || mode == InterstellarShipEntity.MODE_MANUAL_FLIGHT)) {
			line2 = Component.translatable("hud.galacticpurpose.passenger_controls_hint").getString();
		}

		if (mode == InterstellarShipEntity.MODE_MANUAL_FLIGHT) {
			renderManualFlightInstruments(mc, g, ship, sw, sh);
		} else if (mode != InterstellarShipEntity.MODE_PARKED) {
			renderVerticalOrbitGauge(mc, g, ship, sw, sh);
		}

		String linkStr = switch (link) {
			case OPEN -> "LINK: OPEN";
			case CLOSED, DESTROYED -> "SIGNAL LOST!";
			case UNLINKED -> "LINK: LOCAL";
		};
		int linkColor = link == WormholeLinkCalculator.LinkStatus.OPEN ? 0xFF22C55E
			: (signalLost ? 0xFFEF4444 : 0xFF94A3B8);

		int topLineW = mc.font.width(modeStr) + mc.font.width(linkStr) + 28;
		int boxW = Math.max(272, Math.max(topLineW, mc.font.width(line2) + 20));
		int boxH = progressBar >= 0.0f ? 44 : 38;
		int x = (sw - boxW) / 2;
		int y = 8;

		g.fill(x, y, x + boxW, y + boxH, 0xD2080E1A);
		g.renderOutline(x, y, boxW, boxH, signalLost ? 0xFFEF4444 : 0xFF38BDF8);
		g.drawString(mc.font, modeStr, x + 8, y + 5, 0xFF7DD3FC, false);
		g.drawString(mc.font, linkStr, x + boxW - mc.font.width(linkStr) - 8, y + 5, linkColor, false);

		if (progressBar >= 0.0f) {
			int barX = x + 10;
			int barY = y + 17;
			int barW = boxW - 20;
			g.fill(barX, barY, barX + barW, barY + 5, 0xFF172338);
			g.fill(barX, barY, barX + Math.round(barW * progressBar), barY + 5, barColor);
			g.drawCenteredString(mc.font, line2, sw / 2, y + 27, 0xFFFACC15);
		} else {
			g.drawCenteredString(mc.font, line2, sw / 2, y + 21, 0xFFFACC15);
		}

		renderFlightComputerCard(mc, g, sw, sh, fcDesc, fcStats, fcAction, signalLost ? 0xFFEF4444 : barColor);
	}

	/**
	 * Compact Right-Side Mission Flight Computer Panel giving clear plain-language status, live telemetry, and next action!
	 */
	private static void renderFlightComputerCard(
		Minecraft mc, GuiGraphics g, int sw, int sh,
		String statusDesc, String[] stats, String nextAction, int accentColor
	) {
		int cardW = 166;
		int x = sw - cardW - 8;
		int innerW = cardW - 12;

		List<FormattedCharSequence> descLines = mc.font.split(Component.literal(statusDesc), innerW);
		List<FormattedCharSequence> actLines = mc.font.split(Component.literal(nextAction), innerW);

		int descH = Math.min(descLines.size(), 4) * 9;
		int statsH = stats.length * 10;
		int actH = Math.min(actLines.size(), 3) * 9;
		int cardH = 18 + descH + 6 + statsH + 8 + actH + 8;

		int marsBottom = MarsHudOverlay.computeCurrentBottomY(mc);
		int baseY = marsBottom > 0 ? (marsBottom + 6) : 56;
		int y = Math.min(baseY, Math.max(8, sh - cardH - 6));

		g.fill(x, y, x + cardW, y + cardH, 0xC8070D18);
		g.renderOutline(x, y, cardW, cardH, accentColor);
		g.fill(x + 1, y + 1, x + cardW - 1, y + 14, 0xFF101C30);
		g.drawString(mc.font, Component.translatable("hud.galacticpurpose.fc_header"), x + 6, y + 3, accentColor, true);

		int cy = y + 18;
		for (int i = 0; i < Math.min(descLines.size(), 4); i++) {
			g.drawString(mc.font, descLines.get(i), x + 6, cy, 0xFFE2E8F0, false);
			cy += 9;
		}
		cy += 4;
		g.fill(x + 6, cy, x + cardW - 6, cy + 1, 0xFF1E3A5F);
		cy += 4;
		for (String st : stats) {
			g.drawString(mc.font, st, x + 6, cy, 0xFF7DD3FC, false);
			cy += 10;
		}
		cy += 3;
		int actBoxTop = cy;
		g.fill(x + 4, actBoxTop, x + cardW - 4, actBoxTop + actH + 6, 0x9913261E);
		g.fill(x + 4, actBoxTop, x + 6, actBoxTop + actH + 6, 0xFF22C55E);
		cy += 3;
		for (int i = 0; i < Math.min(actLines.size(), 3); i++) {
			g.drawString(mc.font, actLines.get(i), x + 9, cy, 0xFF4ADE80, false);
			cy += 9;
		}
	}

	private static void renderCenterCountdownOverlay(Minecraft mc, GuiGraphics g, int sw, int sh, int sec, float progress) {
		String bigText = sec > 0 ? ("T - " + sec) : "IGNITION!";
		int color = sec <= 3 ? 0xFFF97316 : 0xFFFACC15;
		int cy = sh / 2 - 42;
		g.pose().pushPose();
		g.pose().translate(sw / 2.0f, cy, 0.0f);
		g.pose().scale(2.4f, 2.4f, 1.0f);
		g.drawCenteredString(mc.font, bigText, 0, 0, color);
		g.pose().popPose();

		String sub = Component.translatable("hud.galacticpurpose.countdown_sub", Math.round(progress * 100.0f)).getString();
		g.drawCenteredString(mc.font, sub, sw / 2, cy + 24, 0xFFE2E8F0);
	}

	/**
	 * Galacticraft-inspired Vertical Ascent / Descent Trajectory Gauge:
	 * Shows the shaded planet orb below, atmospheric band, 120 km orbital wormhole gate at top,
	 * and a gliding Horizon Lander sprite rising/descending smoothly with live altitude & thruster fire.
	 */
	private static void renderVerticalOrbitGauge(Minecraft mc, GuiGraphics g, InterstellarShipEntity ship, int sw, int sh) {
		int gx = 10;
		int gh = 148;
		int gy = Math.max(54, (sh - gh) / 2);
		int gw = 48;

		g.fill(gx, gy, gx + gw, gy + gh, 0xCC070E1C);
		g.renderOutline(gx, gy, gw, gh, 0xFF38BDF8);

		int cx = gx + gw / 2;
		int topNodeY = gy + 15;
		int planetCenterY = gy + gh - 19;
		int trackTop = topNodeY + 9;
		int trackBottom = planetCenterY - 11;
		int trackH = trackBottom - trackTop;

		// Top 120 km Wormhole Orbit Gate badge
		g.fill(cx - 5, topNodeY - 5, cx + 6, topNodeY + 6, 0xFF0EA5E9);
		g.fill(cx - 3, topNodeY - 3, cx + 4, topNodeY + 4, 0xFFBAE6FD);
		g.fill(cx - 1, topNodeY - 1, cx + 2, topNodeY + 2, 0xFFFFFFFF);
		g.drawCenteredString(mc.font, "120km", cx, gy + 3, 0xFF7DD3FC);

		// Vertical trajectory track with atmospheric gradient (sky cyan bottom -> vacuum dark top)
		int atmoSplit = trackTop + (trackH * 55) / 100;
		g.fill(cx - 1, trackTop, cx + 2, atmoSplit, 0xFF1E293B);
		g.fill(cx - 1, atmoSplit, cx + 2, trackBottom, 0xFF0284C7);
		for (int i = 0; i <= 4; i++) {
			int ty = trackTop + (trackH * i) / 4;
			g.fill(cx - 5, ty, cx + 6, ty + 1, 0x8838BDF8);
		}

		// Bottom shaded mini planet orb (tinted by current world dimension)
		String dimPath = mc.level != null ? mc.level.dimension().location().getPath() : "overworld";
		int planetRim = 0xFF38BDF8;
		int planetBody = 0xFF15803D;
		int planetHighlight = 0xFF22C55E;
		if (dimPath.contains("hephaestus")) {
			planetRim = 0xFFF97316;
			planetBody = 0xFF991B1B;
			planetHighlight = 0xFFEA580C;
		} else if (dimPath.contains("pelagia")) {
			planetRim = 0xFF38BDF8;
			planetBody = 0xFF0369A1;
			planetHighlight = 0xFF0EA5E9;
		} else if (dimPath.contains("nyx")) {
			planetRim = 0xFFA855F7;
			planetBody = 0xFF312E81;
			planetHighlight = 0xFF6366F1;
		}
		g.fill(cx - 7, planetCenterY - 6, cx + 8, planetCenterY + 7, planetRim);
		g.fill(cx - 6, planetCenterY - 7, cx + 7, planetCenterY + 8, planetRim);
		g.fill(cx - 6, planetCenterY - 5, cx + 7, planetCenterY + 6, planetBody);
		g.fill(cx - 5, planetCenterY - 6, cx + 6, planetCenterY + 7, planetBody);
		g.fill(cx - 4, planetCenterY - 5, cx + 2, planetCenterY + 1, planetHighlight);

		// Compute normalized vertical rail position: 0 = surface, 1 = orbital exit / upper entry
		int mode = ship.shipMode();
		float progress;
		if (mode == InterstellarShipEntity.MODE_AUTO_DESCENT) {
			progress = Mth.clamp(ship.groundAltitude() / 56.0f, 0.0f, 1.0f);
		} else if (mode == InterstellarShipEntity.MODE_ORBITAL_ASCENT) {
			progress = Mth.clamp(ship.syncedAscentTicks() / (float) StarshipFlightPhysics.ASCENT_DURATION_TICKS, 0.0f, 1.0f);
		} else {
			progress = 0.02f;
		}
		int shipY = trackBottom - Math.round(progress * trackH);

		// Mini delta Horizon Lander sprite moving along the gauge + thruster flare
		g.fill(cx - 1, shipY - 4, cx + 2, shipY + 3, 0xFFF8FAFC);
		g.fill(cx - 3, shipY - 1, cx + 4, shipY + 3, 0xFFCBD5E1);
		g.fill(cx - 5, shipY + 1, cx + 6, shipY + 3, 0xFF38BDF8);
		g.fill(cx - 1, shipY - 3, cx + 2, shipY - 1, 0xFF0284C7);
		if (ship.thrustVisual() > 0.05f && (mc.gui.getGuiTicks() % 2 == 0)) {
			int flameColor = mode == InterstellarShipEntity.MODE_AUTO_DESCENT ? 0xFFFACC15 : 0xFFF97316;
			g.fill(cx - 2, shipY + 3, cx + 3, shipY + 6, flameColor);
			g.fill(cx - 1, shipY + 6, cx + 2, shipY + 8, 0xFFFFFFFF);
		}

		String pctLabel = mode == InterstellarShipEntity.MODE_AUTO_DESCENT
			? Math.round(ship.groundAltitude()) + "m"
			: Math.round(progress * 100.0f) + "%";
		g.drawCenteredString(mc.font, pctLabel, cx, gy + gh - 10, 0xFFE2E8F0);
	}

	/**
	 * Glass-cockpit Manual Flight Instruments:
	 * - Live tilting Artificial Horizon (Pitch + Roll attitude indicator)
	 * - Throttle Lever % bar, Vector Nozzle angle (VTOL 90° <-> JET 0°), Gear & Hull Integrity bars
	 * - Flashing Master Caution annunciators (STALL, FLAMEOUT, SINK RATE, LOW HULL)
	 */
	private static void renderManualFlightInstruments(Minecraft mc, GuiGraphics g, InterstellarShipEntity ship, int sw, int sh) {
		int panelX = 10;
		int panelW = 114;
		int panelH = 98;
		int panelY = Math.max(54, (sh - panelH) / 2);

		g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xCC060C18);
		g.renderOutline(panelX, panelY, panelW, panelH, 0xFF38BDF8);

		// 1. Artificial Horizon (56x56 pixel scan-rendered live pitch/roll attitude globe!)
		int hx = panelX + 6;
		int hy = panelY + 6;
		int hs = 56;
		float pitch = ship.pitchDeg();
		float rollRad = (float) Math.toRadians(ship.rollDeg());
		float cosR = Mth.cos(rollRad);
		float sinR = Mth.sin(rollRad);
		float pitchPx = Mth.clamp(pitch * 0.52f, -24.0f, 24.0f);
		float half = hs * 0.5f;

		for (int sy = 0; sy < hs; sy += 2) {
			float dy = (sy + 1) - half;
			for (int sx = 0; sx < hs; sx += 2) {
				float dx = (sx + 1) - half;
				// Rotate screen point by -roll so horizon tilts opposite to aircraft right bank!
				float rotY = dx * sinR + dy * cosR - pitchPx;
				int col;
				if (Math.abs(rotY) < 1.3f) {
					col = 0xFFE0F2FE; // Crisp bright artificial horizon line
				} else if (rotY < 0.0f) {
					col = 0xFF0C4A6E; // Sky hemisphere
				} else {
					col = 0xFF3F2312; // Ground hemisphere
				}
				g.fill(hx + sx, hy + sy, hx + sx + 2, hy + sy + 2, col);
			}
		}
		g.renderOutline(hx, hy, hs, hs, 0xFF7DD3FC);
		// Fixed yellow central aircraft boresight reticle (- v -)
		int hcx = hx + hs / 2;
		int hcy = hy + hs / 2;
		g.fill(hcx - 12, hcy, hcx - 4, hcy + 2, 0xFFFACC15);
		g.fill(hcx + 5, hcy, hcx + 13, hcy + 2, 0xFFFACC15);
		g.fill(hcx - 1, hcy, hcx + 2, hcy + 3, 0xFFFACC15);

		// Attitude numeric readout below horizon
		g.drawString(mc.font, String.format("P:%+d° R:%+d°", Math.round(pitch), Math.round(ship.rollDeg())),
			hx, hy + hs + 4, 0xFFCBD5E1, false);

		// 2. Vertical Throttle Bar & Nozzle/Gear/Hull status stack on right side of panel
		int tx = hx + hs + 6;
		int ty = hy;
		int th = 56;
		int tw = 10;
		g.fill(tx, ty, tx + tw, ty + th, 0xFF0F172A);
		g.renderOutline(tx, ty, tw, th, 0xFF475569);
		int thrFill = Math.round((th - 2) * Mth.clamp(ship.throttle(), 0.0f, 1.0f));
		int thrCol = ship.isFlameoutSynced() ? 0xFFEF4444 : (ship.throttle() > 0.85f ? 0xFFF97316 : 0xFF22D3EE);
		if (thrFill > 0) {
			g.fill(tx + 1, ty + th - 1 - thrFill, tx + tw - 1, ty + th - 1, thrCol);
		}
		g.drawString(mc.font, "T", tx + 2, ty + th + 4, 0xFF7DD3FC, false);

		// Compact right column indicators (THR%, HVR/VTOL/JET, VEC°, GEAR, HULL%)
		int ix = tx + tw + 4;
		g.drawString(mc.font, Math.round(ship.throttle() * 100.0f) + "%", ix, ty + 1, thrCol, false);
		String modeBadge = ship.isHoverModeSynced() ? "HVR" : (ship.isVtolModeSynced() ? "VTOL" : "JET");
		int modeBadgeCol = ship.isHoverModeSynced() ? 0xFF4ADE80 : (ship.isVtolModeSynced() ? 0xFF38BDF8 : 0xFFF59E0B);
		g.drawString(mc.font, modeBadge, ix, ty + 14, modeBadgeCol, false);
		g.drawString(mc.font, Math.round(ship.syncedVectorAngle()) + "°", ix, ty + 24, 0xFF94A3B8, false);
		g.drawString(mc.font, ship.isGearDownSynced() ? "G:DN" : "G:UP", ix, ty + 37,
			ship.isGearDownSynced() ? 0xFF4ADE80 : 0xFF94A3B8, false);
		int hullInt = Math.round(ship.hullIntegrity());
		int hullCol = hullInt >= 65 ? 0xFF4ADE80 : (hullInt >= 35 ? 0xFFFACC15 : 0xFFEF4444);
		g.drawString(mc.font, "H:" + hullInt + "%", ix, ty + 48, hullCol, false);

		// Bottom full-width Hull Integrity bar
		int hbx = panelX + 6;
		int hby = panelY + panelH - 12;
		int hbw = panelW - 12;
		g.fill(hbx, hby, hbx + hbw, hby + 5, 0xFF172338);
		g.fill(hbx, hby, hbx + Math.round(hbw * Mth.clamp(ship.hullIntegrity() / 100.0f, 0.0f, 1.0f)), hby + 5, hullCol);

		// 3. Flashing Master Caution Annunciators
		boolean flash = ((mc.gui.getGuiTicks() / 6) % 2) == 0;
		String warn = null;
		int warnCol = 0xFFEF4444;
		if (ship.isFlameoutSynced()) {
			warn = Component.translatable("hud.galacticpurpose.warn_flameout").getString();
			warnCol = 0xFFF97316;
		} else if (ship.isStallingSynced()) {
			warn = Component.translatable("hud.galacticpurpose.warn_stall").getString();
			warnCol = 0xFFEF4444;
		} else if (ship.isHighSinkSynced() && ship.groundAltitude() < 36.0f) {
			warn = Component.translatable("hud.galacticpurpose.warn_sink_rate").getString();
			warnCol = 0xFFF59E0B;
		} else if (ship.hullIntegrity() < 35.0f) {
			warn = Component.translatable("hud.galacticpurpose.warn_low_hull", hullInt).getString();
			warnCol = 0xFFEF4444;
		}
		if (warn != null && flash) {
			int ww = mc.font.width(warn) + 18;
			int wx = (sw - ww) / 2;
			int wy = 58;
			g.fill(wx, wy, wx + ww, wy + 16, 0xD8260808);
			g.renderOutline(wx, wy, ww, 16, warnCol);
			g.drawCenteredString(mc.font, warn, sw / 2, wy + 4, warnCol);
		}
	}
}
