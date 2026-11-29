package com.galacticpurpose.terraforming;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarsMagnetosphereRulesTest {
	@Test
	void sixSectorDipoleGridMitigatesCmeRadiationAndHaltsAtmosphericStripping() {
		assertEquals(0, MarsMagnetosphereRules.sectorIndexForPos(0, -420));
		assertEquals(3, MarsMagnetosphereRules.sectorIndexForPos(10, 405));
		assertEquals(-1, MarsMagnetosphereRules.sectorIndexForPos(0, 0));

		assertEquals(0, MarsMagnetosphereRules.activeTowerCount(0));
		assertEquals(1.0f, MarsMagnetosphereRules.cmeRadiationMultiplier(0), 0.001f);
		assertEquals(1.0f, MarsMagnetosphereRules.atmosphereStrippingMultiplier(0), 0.001f);

		int halfMask = (1 << 0) | (1 << 2) | (1 << 4);
		assertEquals(3, MarsMagnetosphereRules.activeTowerCount(halfMask));
		assertEquals(0.5f, MarsMagnetosphereRules.magneticShieldFraction(halfMask), 0.001f);
		assertEquals(0.5f, MarsMagnetosphereRules.atmosphereStrippingMultiplier(halfMask), 0.001f);

		int fullMask = MarsMagnetosphereRules.ALL_SECTORS_MASK;
		assertEquals(6, MarsMagnetosphereRules.activeTowerCount(fullMask));
		assertEquals(0.15f, MarsMagnetosphereRules.cmeRadiationMultiplier(fullMask), 0.001f);
		assertEquals(0.0f, MarsMagnetosphereRules.atmosphereStrippingMultiplier(fullMask), 0.001f);
		assertEquals(-1, MarsMagnetosphereRules.nearestMissingSector(fullMask, 0, 0));

		assertTrue(MarsMagnetosphereRules.nearestMissingSector(0, 0, -300) == 0);
	}
}
