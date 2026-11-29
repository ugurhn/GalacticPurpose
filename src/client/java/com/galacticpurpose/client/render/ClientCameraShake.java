package com.galacticpurpose.client.render;

import com.galacticpurpose.client.hud.ClientMarsState;
import com.galacticpurpose.client.hud.ClientOrbitalTransitState;
import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.entity.SingularityCollapseEntity;
import com.galacticpurpose.terraforming.SolarStormPhase;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * Smooth damped cinema camera trauma controller driving subtle tactile cockpit vibration
 * during rocket liftoff, atmospheric re-entry, active Mars CME storms, and Singularity Collapses.
 */
public final class ClientCameraShake {
	private static float trauma = 0.0f;
	private static float prevTrauma = 0.0f;
	private static float lastObservedHull = 100.0f;

	private ClientCameraShake() {
	}

	public static void addTrauma(float amount) {
		trauma = Mth.clamp(trauma + amount, 0.0f, 1.0f);
	}

	public static void tick(Minecraft mc) {
		prevTrauma = trauma;
		trauma = Math.max(0.0f, trauma - 0.055f);
		if (mc.level == null || mc.player == null) {
			trauma = 0.0f;
			prevTrauma = 0.0f;
			return;
		}
		// Rocket engine vibration when piloting or standing close to an active Horizon Lander
		if (mc.player.getVehicle() instanceof InterstellarShipEntity ship) {
			int m = ship.shipMode();
			if (m == InterstellarShipEntity.MODE_ORBITAL_ASCENT) {
				trauma = Math.max(trauma, 0.36f);
			} else if (m == InterstellarShipEntity.MODE_RUNWAY_LAUNCH || m == InterstellarShipEntity.MODE_AUTO_DESCENT) {
				trauma = Math.max(trauma, 0.24f);
			} else if (m == InterstellarShipEntity.MODE_COUNTDOWN) {
				trauma = Math.max(trauma, 0.14f * ship.thrustVisual());
			} else if (m == InterstellarShipEntity.MODE_MANUAL_FLIGHT) {
				float curHull = ship.hullIntegrity();
				if (curHull < lastObservedHull - 0.5f) {
					addTrauma(Mth.clamp((lastObservedHull - curHull) * 0.04f, 0.25f, 0.85f));
				}
				lastObservedHull = curHull;
				if (ship.thrustVisual() > 0.08f) {
					trauma = Math.max(trauma, 0.09f * ship.thrustVisual());
				}
				if (ship.isStallingSynced()) {
					trauma = Math.max(trauma, 0.22f);
				}
			} else {
				lastObservedHull = ship.hullIntegrity();
			}
		} else if (ClientOrbitalTransitState.inTransit() && ClientOrbitalTransitState.reentryActive()) {
			trauma = Math.max(trauma, 0.25f + ClientOrbitalTransitState.entryProgress() * 0.28f);
		}

		// Exposed during active Mars Red Giant CME solar storm
		if (ClientMarsState.isActiveInDimension()
			&& ClientMarsState.isRedGiantActive()
			&& ClientMarsState.getStormPhase() == SolarStormPhase.ACTIVE
			&& ClientMarsState.getShelterLeakPercent() > 15.0f) {
			trauma = Math.max(trauma, 0.22f * (ClientMarsState.getShelterLeakPercent() / 100.0f));
		}

		// Nearby Singularity Collapse gravitational rumble
		for (SingularityCollapseEntity sc : mc.level.getEntitiesOfClass(
			SingularityCollapseEntity.class, mc.player.getBoundingBox().inflate(180.0)
		)) {
			double d = Math.sqrt(mc.player.distanceToSqr(sc));
			float prox = Mth.clamp((float) (1.0 - d / 180.0), 0.0f, 1.0f);
			trauma = Math.max(trauma, sc.isDetonating() ? prox * 0.95f : prox * 0.42f);
		}
	}

	public static float currentAmplitude(float partialTick) {
		float t = Mth.lerp(partialTick, prevTrauma, trauma);
		return t * t;
	}

	public static void reset() {
		trauma = 0.0f;
		prevTrauma = 0.0f;
	}
}
