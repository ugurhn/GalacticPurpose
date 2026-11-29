package com.galacticpurpose.exoplanet;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExoplanetGravityCalculatorTest {

	@Test
	void trueTwoBulgeTidalGravityIsLighterAtZenithAndNadirAndHeavierAtHorizons() {
		// Time 6000 = zenith (sin = +1, cos(2*phase) = -1 -> lighter)
		ExoplanetGravityCalculator.GravityReading zenith =
			ExoplanetGravityCalculator.evaluate(ExoplanetRoute.PELAGIA_9, 6000L);
		// Time 18000 = nadir (sin = -1, cos(2*phase) = -1 -> lighter tidal bulge on opposite side too!)
		ExoplanetGravityCalculator.GravityReading nadir =
			ExoplanetGravityCalculator.evaluate(ExoplanetRoute.PELAGIA_9, 18000L);
		// Time 0 = horizon (quadrature, cos(2*phase) = +1 -> tidal compression increases felt gravity!)
		ExoplanetGravityCalculator.GravityReading horizon =
			ExoplanetGravityCalculator.evaluate(ExoplanetRoute.PELAGIA_9, 0L);

		assertTrue(zenith.blackHoleElevation() > 0.95f, "Black hole should be overhead at dayTime 6000");
		assertTrue(nadir.blackHoleElevation() < -0.95f, "Black hole should be opposite at dayTime 18000");
		assertTrue(zenith.effectiveG() < zenith.baseG(), "Overhead black hole must reduce felt gravity");
		assertTrue(nadir.effectiveG() < nadir.baseG(), "Opposite-side tidal bulge must also reduce felt gravity");
		assertTrue(horizon.effectiveG() > horizon.baseG(), "Horizon quadrature must compress/increase felt gravity");
		assertEquals(1.30f, zenith.baseG(), 0.001f);
	}

	@Test
	void nyxIsLowGravityAndSanctuaryMatchesChronicleSpecs() {
		ExoplanetGravityCalculator.GravityReading nyxMid =
			ExoplanetGravityCalculator.evaluate(ExoplanetRoute.NYX_0, 3000L);
		ExoplanetGravityCalculator.GravityReading sanctuaryMid =
			ExoplanetGravityCalculator.evaluate(ExoplanetRoute.SANCTUARY, 3000L);

		assertEquals(0.45f, nyxMid.effectiveG(), 0.01f);
		assertEquals(0.90f, sanctuaryMid.effectiveG(), 0.01f);
	}

	@Test
	void nonExoplanetReturnsStandardOneG() {
		ExoplanetGravityCalculator.GravityReading earth =
			ExoplanetGravityCalculator.evaluate(GalacticPurpose.id("overworld"), 6000L);
		assertEquals(1.0f, earth.effectiveG(), 0.001f);
	}
}
