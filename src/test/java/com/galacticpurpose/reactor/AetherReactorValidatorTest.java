package com.galacticpurpose.reactor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AetherReactorValidatorTest {

	@Test
	void evaluatesExclusiveSanctuaryFuelsAndCoolantsAccurately() {
		AetherReactorValidator.FuelSpec aetherium = AetherReactorValidator.evaluateFuelById("aetherium_crystal");
		assertNotNull(aetherium);
		assertTrue(aetherium.baseRfPerTick() >= 25_000L);

		assertNull(AetherReactorValidator.evaluateFuelById("coal"));

		assertEquals(
			12_500L,
			AetherReactorValidator.evaluateActiveOutput(aetherium.baseRfPerTick(), AetherReactorValidator.evaluateCoolantById("air"))
		);
		assertEquals(
			25_000L,
			AetherReactorValidator.evaluateActiveOutput(aetherium.baseRfPerTick(), AetherReactorValidator.evaluateCoolantById("packed_ice"))
		);
		assertEquals(
			35_000L,
			AetherReactorValidator.evaluateActiveOutput(aetherium.baseRfPerTick(), AetherReactorValidator.evaluateCoolantById("blue_ice"))
		);
	}
}
