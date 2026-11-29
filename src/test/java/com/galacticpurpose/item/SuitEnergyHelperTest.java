package com.galacticpurpose.item;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SuitEnergyHelperTest {

	@Test
	void activeHazardsConsumeExactRfPerTickRate() {
		assertEquals(25L, SuitEnergyHelper.evaluateDrainPerTick(
			SuitEnergyHelper.HazardMode.OVERWORLD_CRITICAL, true, false
		));
		assertEquals(50L, SuitEnergyHelper.evaluateDrainPerTick(
			SuitEnergyHelper.HazardMode.OVERWORLD_TERMINAL, true, false
		));
		assertEquals(60L, SuitEnergyHelper.evaluateDrainPerTick(
			SuitEnergyHelper.HazardMode.MARS_CME_STORM, true, false
		));
		assertEquals(75L, SuitEnergyHelper.evaluateDrainPerTick(
			SuitEnergyHelper.HazardMode.EXOPLANET_THERMAL, true, false
		));
		assertEquals(85L, SuitEnergyHelper.evaluateDrainPerTick(
			SuitEnergyHelper.HazardMode.EXOPLANET_PRESSURE, true, false
		));
	}

	@Test
	void shelteredAndInactiveHazardsConsumeZeroRfPerTick() {
		for (SuitEnergyHelper.HazardMode mode : SuitEnergyHelper.HazardMode.values()) {
			assertEquals(0L, SuitEnergyHelper.evaluateDrainPerTick(mode, false, false),
				"Inactive hazard must draw 0 RF/t for " + mode);
			assertEquals(0L, SuitEnergyHelper.evaluateDrainPerTick(mode, true, true),
				"Sheltered / Sanctuary must draw 0 RF/t for " + mode);
			assertEquals(0L, SuitEnergyHelper.computeIntervalCost(mode, true, true, 20),
				"Sheltered interval cost must be 0 RF");
		}
		assertEquals(1_700L, SuitEnergyHelper.computeIntervalCost(
			SuitEnergyHelper.HazardMode.EXOPLANET_PRESSURE, true, false, 20
		));
	}
}
