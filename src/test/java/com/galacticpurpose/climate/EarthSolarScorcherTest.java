package com.galacticpurpose.climate;

import com.galacticpurpose.stellar.StellarStage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EarthSolarScorcherTest {

	@Test
	void solarScorchingStartsAtCriticalDay35NoonAndStopsAtNightOrAfterReplacement() {
		assertFalse(EarthSolarScorcher.shouldScorchAt(CollapsePhase.STABLE, StellarStage.DYING_RED_GIANT, 6000L, 0.0f));
		assertFalse(EarthSolarScorcher.shouldScorchAt(CollapsePhase.WARNING, StellarStage.DYING_RED_GIANT, 6000L, 0.3f));

		// Day 35 CRITICAL reaches severity 0.50 during daytime
		assertTrue(EarthSolarScorcher.shouldScorchAt(CollapsePhase.CRITICAL, StellarStage.DYING_RED_GIANT, 6000L, 0.5f));
		assertFalse(EarthSolarScorcher.shouldScorchAt(CollapsePhase.CRITICAL, StellarStage.DYING_RED_GIANT, 15000L, 0.5f));

		// TERMINAL always scorches during daytime
		assertTrue(EarthSolarScorcher.shouldScorchAt(CollapsePhase.TERMINAL, StellarStage.DYING_RED_GIANT, 3000L, 1.0f));
		assertFalse(EarthSolarScorcher.shouldScorchAt(CollapsePhase.TERMINAL, StellarStage.DYING_RED_GIANT, 18000L, 1.0f));

		// Once dying sun is voided/replaced, scorching stops permanently
		assertFalse(EarthSolarScorcher.shouldScorchAt(CollapsePhase.TERMINAL, StellarStage.SOLAR_VOIDED_DARKNESS, 6000L, 1.0f));
		assertFalse(EarthSolarScorcher.shouldScorchAt(CollapsePhase.TERMINAL, StellarStage.NEW_STAR_IGNITED, 6000L, 1.0f));
		assertFalse(EarthSolarScorcher.shouldScorchAt(CollapsePhase.TERMINAL, StellarStage.EARTH_SELF_SUSTAINING, 6000L, 1.0f));
	}
}
