package com.galacticpurpose.stellar;

/**
 * Pure deterministic rules for Stellar Engineering coordinates, wormhole destabilizer
 * energy gates, protostar ignition gates, and Earth restoration progress.
 */
public final class StellarEngineeringCalculator {
	public static final long CONSOLE_CAPACITY_RF = 5_000_000L;
	public static final long CONSOLE_MAX_INSERT_RF_PER_TICK = 50_000L;
	public static final long STAGE1_RF_COST = 1_500_000L;
	public static final long STAGE2_RF_COST = 2_500_000L;
	public static final int SWALLOW_DURATION_TICKS = 240;
	public static final int GENESIS_DURATION_TICKS = 220;
	public static final int EVENT_NONE = 0;
	public static final int EVENT_SWALLOW = 1;
	public static final int EVENT_GENESIS = 2;
	public static final double EARTH_RESTORATION_TARGET_POINTS = 10_000.0;
	public static final int VANTAGE_JUMP_FUEL_COST = 150;

	private StellarEngineeringCalculator() {
	}

	public enum ActionCheck {
		OK,
		WRONG_STAGE,
		WRONG_VANTAGE,
		MISSING_MATRIX,
		MISSING_MODULE,
		TARGET_NOT_LOCKED,
		INSUFFICIENT_RF,
		EVENT_IN_PROGRESS
	}

	public static ActionCheck validateStage1Lock(
		StellarStage stage,
		boolean eventActive,
		boolean hasMatrix,
		boolean hasDestabilizerCoil,
		long storedRf
	) {
		if (eventActive) {
			return ActionCheck.EVENT_IN_PROGRESS;
		}
		if (stage != StellarStage.DYING_RED_GIANT && stage != StellarStage.VOID_TRANSIT_LOCKED) {
			return ActionCheck.WRONG_STAGE;
		}
		if (!hasMatrix) {
			return ActionCheck.MISSING_MATRIX;
		}
		if (!hasDestabilizerCoil) {
			return ActionCheck.MISSING_MODULE;
		}
		if (storedRf < STAGE1_RF_COST) {
			return ActionCheck.INSUFFICIENT_RF;
		}
		return ActionCheck.OK;
	}

	public static ActionCheck validateStage1Destabilize(
		StellarStage stage,
		boolean targetLocked,
		StellarVantageMode vantageMode,
		boolean eventActive,
		boolean hasMatrix,
		boolean hasDestabilizerCoil,
		long storedRf
	) {
		if (eventActive) {
			return ActionCheck.EVENT_IN_PROGRESS;
		}
		if (stage != StellarStage.DYING_RED_GIANT && stage != StellarStage.VOID_TRANSIT_LOCKED) {
			return ActionCheck.WRONG_STAGE;
		}
		if (vantageMode != StellarVantageMode.DEEP_VOID_VANTAGE) {
			return ActionCheck.WRONG_VANTAGE;
		}
		if (!targetLocked) {
			return ActionCheck.TARGET_NOT_LOCKED;
		}
		if (!hasMatrix) {
			return ActionCheck.MISSING_MATRIX;
		}
		if (!hasDestabilizerCoil) {
			return ActionCheck.MISSING_MODULE;
		}
		if (storedRf < STAGE1_RF_COST) {
			return ActionCheck.INSUFFICIENT_RF;
		}
		return ActionCheck.OK;
	}

	public static ActionCheck validateStage2Ignite(
		StellarStage stage,
		StellarVantageMode vantageMode,
		boolean eventActive,
		boolean hasMatrix,
		boolean hasProtostarSeed,
		long storedRf
	) {
		if (eventActive) {
			return ActionCheck.EVENT_IN_PROGRESS;
		}
		if (stage != StellarStage.SOLAR_VOIDED_DARKNESS) {
			return ActionCheck.WRONG_STAGE;
		}
		if (vantageMode != StellarVantageMode.EARTH_ORBIT_GENESIS) {
			return ActionCheck.WRONG_VANTAGE;
		}
		if (!hasMatrix) {
			return ActionCheck.MISSING_MATRIX;
		}
		if (!hasProtostarSeed) {
			return ActionCheck.MISSING_MODULE;
		}
		if (storedRf < STAGE2_RF_COST) {
			return ActionCheck.INSUFFICIENT_RF;
		}
		return ActionCheck.OK;
	}

	public static float computeEventProgress(int eventKind, int eventTicks) {
		if (eventKind == EVENT_NONE || eventTicks <= 0) {
			return 0.0f;
		}
		int duration = eventKind == EVENT_SWALLOW ? SWALLOW_DURATION_TICKS : GENESIS_DURATION_TICKS;
		return Math.min(1.0f, Math.max(0.0f, eventTicks / (float) duration));
	}

	public static float computeEarthRestorationProgress(double points) {
		if (points <= 0.0 || !Double.isFinite(points)) {
			return 0.0f;
		}
		return (float) Math.min(1.0, points / EARTH_RESTORATION_TARGET_POINTS);
	}
}
