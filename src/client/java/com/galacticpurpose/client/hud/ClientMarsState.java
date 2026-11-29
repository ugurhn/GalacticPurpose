package com.galacticpurpose.client.hud;

import com.galacticpurpose.compat.SpaceCompatManager;
import com.galacticpurpose.network.MarsStageTransitionPayload;
import com.galacticpurpose.network.MarsSyncPayload;
import com.galacticpurpose.terraforming.MarsProgressSnapshot;
import com.galacticpurpose.terraforming.MarsTerraformingCalculator;
import com.galacticpurpose.terraforming.SolarStormPhase;
import net.minecraft.util.Mth;

/**
 * Client-side cache of synced Mars terraforming, Magnetosphere dipole grid, Red Giant,
 * Solar Storm telemetry, and cinematic stage-transition fade overlays.
 */
public final class ClientMarsState {
	private static final long STAGE_FADE_DURATION_MS = 4500L;

	private static boolean activeInDimension = false;
	private static MarsProgressSnapshot snapshot = MarsProgressSnapshot.empty();
	private static boolean redGiantActive = false;
	private static SolarStormPhase stormPhase = SolarStormPhase.DORMANT;
	private static int stormTimerSeconds = 0;
	private static float shelterLeakPercent = 100.0f;
	private static int magnetosphereMask = 0;
	private static boolean magnetoShielded = false;
	private static float smoothStormIntensity = 0.0f;
	private static long lastStormSmoothNanos = 0L;

	private static long stageFadeStartMs = 0L;
	private static String stageTitleKey = "";
	private static String stageSubtitleKey = "";

	private ClientMarsState() {
	}

	public static void apply(MarsSyncPayload payload) {
		activeInDimension = payload.activeInDimension();
		snapshot = MarsTerraformingCalculator.snapshot(
			payload.heatPoints(),
			payload.pressurePoints(),
			payload.oxygenPoints()
		);
		redGiantActive = payload.redGiantActive();
		stormPhase = SolarStormPhase.byOrdinal(payload.stormPhaseOrdinal());
		stormTimerSeconds = payload.stormTimerSeconds();
		shelterLeakPercent = payload.shelterLeakPercent();
		magnetosphereMask = payload.magnetosphereMask();
		magnetoShielded = payload.magnetoShielded();
		SpaceCompatManager.setClientMarsBreathable(activeInDimension && snapshot.breathable());
	}

	public static void triggerStageTransition(MarsStageTransitionPayload payload) {
		stageFadeStartMs = System.currentTimeMillis();
		stageTitleKey = payload.titleKey();
		stageSubtitleKey = payload.subtitleKey();
	}

	public static void reset() {
		activeInDimension = false;
		snapshot = MarsProgressSnapshot.empty();
		redGiantActive = false;
		stormPhase = SolarStormPhase.DORMANT;
		stormTimerSeconds = 0;
		shelterLeakPercent = 100.0f;
		magnetosphereMask = 0;
		magnetoShielded = false;
		smoothStormIntensity = 0.0f;
		lastStormSmoothNanos = 0L;
		stageFadeStartMs = 0L;
		stageTitleKey = "";
		stageSubtitleKey = "";
		SpaceCompatManager.setClientMarsBreathable(false);
	}

	public static boolean isActiveInDimension() {
		return activeInDimension;
	}

	public static MarsProgressSnapshot snapshot() {
		return snapshot;
	}

	public static boolean isRedGiantActive() {
		return redGiantActive;
	}

	public static SolarStormPhase getStormPhase() {
		return stormPhase;
	}

	public static int getStormTimerSeconds() {
		return stormTimerSeconds;
	}

	public static float getShelterLeakPercent() {
		return shelterLeakPercent;
	}

	public static int getMagnetosphereMask() {
		return magnetosphereMask;
	}

	public static boolean isMagnetoShielded() {
		return magnetoShielded
			|| com.galacticpurpose.terraforming.MarsMagnetosphereRules.activeTowerCount(magnetosphereMask) >= 6;
	}

	/**
	 * Frame-rate-independent smooth CME storm intensity (0..1 over ~3 seconds), automatically
	 * fading down to 0 whenever the player is shielded by a Magnetosphere Spire or 6/6 network.
	 */
	public static float smoothStormIntensity() {
		long now = System.nanoTime();
		float dt = lastStormSmoothNanos == 0L ? 0.016f : Mth.clamp((now - lastStormSmoothNanos) / 1.0e9f, 0.0f, 0.12f);
		lastStormSmoothNanos = now;

		float target = 0.0f;
		if (activeInDimension && redGiantActive && !isMagnetoShielded()) {
			if (stormPhase == SolarStormPhase.ACTIVE) {
				target = 1.0f;
			} else if (stormPhase == SolarStormPhase.WARNING) {
				target = 0.24f;
			}
		}
		float rate = target > smoothStormIntensity ? 0.34f : 0.42f;
		if (smoothStormIntensity < target) {
			smoothStormIntensity = Math.min(target, smoothStormIntensity + rate * dt);
		} else if (smoothStormIntensity > target) {
			smoothStormIntensity = Math.max(target, smoothStormIntensity - rate * dt);
		}
		return smoothStormIntensity;
	}

	public static float stageFadeAlpha() {
		if (stageFadeStartMs == 0L) {
			return 0.0f;
		}
		long elapsed = System.currentTimeMillis() - stageFadeStartMs;
		if (elapsed < 0L || elapsed >= STAGE_FADE_DURATION_MS) {
			stageFadeStartMs = 0L;
			return 0.0f;
		}
		float t = elapsed / (float) STAGE_FADE_DURATION_MS;
		if (t < 0.16f) {
			return Mth.clamp(t / 0.16f, 0.0f, 1.0f);
		}
		if (t < 0.72f) {
			return 1.0f;
		}
		return Mth.clamp(1.0f - (t - 0.72f) / 0.28f, 0.0f, 1.0f);
	}

	public static String stageTitleKey() {
		return stageTitleKey;
	}

	public static String stageSubtitleKey() {
		return stageSubtitleKey;
	}
}
