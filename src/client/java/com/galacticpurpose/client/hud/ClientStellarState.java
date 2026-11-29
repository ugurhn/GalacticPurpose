package com.galacticpurpose.client.hud;

import com.galacticpurpose.network.StellarSyncPayload;
import com.galacticpurpose.stellar.NewStarSpectrum;
import com.galacticpurpose.stellar.StellarEngineeringCalculator;
import com.galacticpurpose.stellar.StellarStage;

/**
 * Client-side mirror of Overworld's StellarEngineeringState synchronized via StellarSyncPayload.
 */
public final class ClientStellarState {
	private static volatile StellarStage stage = StellarStage.DYING_RED_GIANT;
	private static volatile NewStarSpectrum spectrum = NewStarSpectrum.GOLDEN_MAIN_SEQUENCE;
	private static volatile boolean stage1TargetLocked = false;
	private static volatile boolean eventActive = false;
	private static volatile int eventKind = StellarEngineeringCalculator.EVENT_NONE;
	private static volatile float eventProgress = 0.0f;
	private static volatile float earthRestorationProgress = 0.0f;

	private ClientStellarState() {
	}

	public static void apply(StellarSyncPayload payload) {
		stage = StellarStage.byOrdinal(payload.stageOrdinal());
		spectrum = NewStarSpectrum.byOrdinal(payload.spectrumOrdinal());
		stage1TargetLocked = payload.stage1TargetLocked();
		eventActive = payload.eventActive();
		eventKind = payload.eventKind();
		eventProgress = payload.eventProgress();
		earthRestorationProgress = payload.earthRestorationProgress();
	}

	public static void reset() {
		stage = StellarStage.DYING_RED_GIANT;
		spectrum = NewStarSpectrum.GOLDEN_MAIN_SEQUENCE;
		stage1TargetLocked = false;
		eventActive = false;
		eventKind = StellarEngineeringCalculator.EVENT_NONE;
		eventProgress = 0.0f;
		earthRestorationProgress = 0.0f;
	}

	public static StellarStage stage() {
		return stage;
	}

	public static NewStarSpectrum spectrum() {
		return spectrum;
	}

	public static boolean isStage1TargetLocked() {
		return stage1TargetLocked;
	}

	public static boolean isEventActive() {
		return eventActive;
	}

	public static int eventKind() {
		return eventKind;
	}

	public static float eventProgress() {
		return eventProgress;
	}

	public static float earthRestorationProgress() {
		return earthRestorationProgress;
	}
}
