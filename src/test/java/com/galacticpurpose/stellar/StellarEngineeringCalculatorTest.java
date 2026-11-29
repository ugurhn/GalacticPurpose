package com.galacticpurpose.stellar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StellarEngineeringCalculatorTest {

	@Test
	void enforcesStage1LockAndDestabilizerPrerequisites() {
		assertEquals(
			StellarEngineeringCalculator.ActionCheck.MISSING_MATRIX,
			StellarEngineeringCalculator.validateStage1Lock(
				StellarStage.DYING_RED_GIANT, false, false, true, StellarEngineeringCalculator.STAGE1_RF_COST
			)
		);
		assertEquals(
			StellarEngineeringCalculator.ActionCheck.INSUFFICIENT_RF,
			StellarEngineeringCalculator.validateStage1Lock(
				StellarStage.DYING_RED_GIANT, false, true, true, 100_000L
			)
		);
		assertEquals(
			StellarEngineeringCalculator.ActionCheck.OK,
			StellarEngineeringCalculator.validateStage1Lock(
				StellarStage.DYING_RED_GIANT, false, true, true, StellarEngineeringCalculator.STAGE1_RF_COST
			)
		);

		assertEquals(
			StellarEngineeringCalculator.ActionCheck.WRONG_VANTAGE,
			StellarEngineeringCalculator.validateStage1Destabilize(
				StellarStage.VOID_TRANSIT_LOCKED, true, StellarVantageMode.NONE,
				false, true, true, StellarEngineeringCalculator.STAGE1_RF_COST
			)
		);
		assertEquals(
			StellarEngineeringCalculator.ActionCheck.TARGET_NOT_LOCKED,
			StellarEngineeringCalculator.validateStage1Destabilize(
				StellarStage.DYING_RED_GIANT, false, StellarVantageMode.DEEP_VOID_VANTAGE,
				false, true, true, StellarEngineeringCalculator.STAGE1_RF_COST
			)
		);
		assertEquals(
			StellarEngineeringCalculator.ActionCheck.OK,
			StellarEngineeringCalculator.validateStage1Destabilize(
				StellarStage.VOID_TRANSIT_LOCKED, true, StellarVantageMode.DEEP_VOID_VANTAGE,
				false, true, true, StellarEngineeringCalculator.STAGE1_RF_COST
			)
		);
	}

	@Test
	void enforcesStage2ProtostarGenesisAndProgressMath() {
		assertEquals(
			StellarEngineeringCalculator.ActionCheck.WRONG_STAGE,
			StellarEngineeringCalculator.validateStage2Ignite(
				StellarStage.DYING_RED_GIANT, StellarVantageMode.EARTH_ORBIT_GENESIS,
				false, true, true, StellarEngineeringCalculator.STAGE2_RF_COST
			)
		);
		assertEquals(
			StellarEngineeringCalculator.ActionCheck.WRONG_VANTAGE,
			StellarEngineeringCalculator.validateStage2Ignite(
				StellarStage.SOLAR_VOIDED_DARKNESS, StellarVantageMode.DEEP_VOID_VANTAGE,
				false, true, true, StellarEngineeringCalculator.STAGE2_RF_COST
			)
		);
		assertEquals(
			StellarEngineeringCalculator.ActionCheck.MISSING_MODULE,
			StellarEngineeringCalculator.validateStage2Ignite(
				StellarStage.SOLAR_VOIDED_DARKNESS, StellarVantageMode.EARTH_ORBIT_GENESIS,
				false, true, false, StellarEngineeringCalculator.STAGE2_RF_COST
			)
		);
		assertEquals(
			StellarEngineeringCalculator.ActionCheck.OK,
			StellarEngineeringCalculator.validateStage2Ignite(
				StellarStage.SOLAR_VOIDED_DARKNESS, StellarVantageMode.EARTH_ORBIT_GENESIS,
				false, true, true, StellarEngineeringCalculator.STAGE2_RF_COST
			)
		);

		assertEquals(0.5f, StellarEngineeringCalculator.computeEventProgress(
			StellarEngineeringCalculator.EVENT_SWALLOW, StellarEngineeringCalculator.SWALLOW_DURATION_TICKS / 2
		), 1e-4f);
		assertEquals(1.0f, StellarEngineeringCalculator.computeEventProgress(
			StellarEngineeringCalculator.EVENT_GENESIS, StellarEngineeringCalculator.GENESIS_DURATION_TICKS + 20
		), 1e-4f);
		assertEquals(0.5f, StellarEngineeringCalculator.computeEarthRestorationProgress(5_000.0), 1e-4f);
	}
}
