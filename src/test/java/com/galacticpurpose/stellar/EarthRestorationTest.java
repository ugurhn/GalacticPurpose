package com.galacticpurpose.stellar;

import com.galacticpurpose.climate.ClimateSnapshot;
import com.galacticpurpose.climate.CollapsePhase;
import com.galacticpurpose.climate.SolarInstabilityCalculator;
import com.galacticpurpose.config.ModConfig;
import com.galacticpurpose.food.ExoNutritionRules;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EarthRestorationTest {

	@Test
	void evaluatesSolarVoidRecoveryAndSelfSustainingZeroHazard() {
		ModConfig cfg = ModConfig.defaults();
		long terminalDay = cfg.terminalDay() + 10L;

		ClimateSnapshot voided = SolarInstabilityCalculator.evaluate(
			terminalDay, 6000L, true, false, false, cfg, StellarStage.SOLAR_VOIDED_DARKNESS, 0.0f
		);
		assertEquals(-60.0f, voided.ambientCelsius(), 0.01f);
		assertEquals(0.0f, voided.heatDamage());
		assertTrue(voided.coldDamage() > 0.0f);
		assertTrue(voided.applyHypothermiaSlowness());

		ClimateSnapshot earlyNewStar = SolarInstabilityCalculator.evaluate(
			terminalDay, 6000L, true, false, false, cfg, StellarStage.NEW_STAR_IGNITED, 0.0f
		);
		assertTrue(earlyNewStar.heatDamage() > 0.0f);

		ClimateSnapshot selfSustainingDay = SolarInstabilityCalculator.evaluate(
			terminalDay, 6000L, true, false, false, cfg, StellarStage.EARTH_SELF_SUSTAINING, 1.0f
		);
		assertEquals(CollapsePhase.STABLE, selfSustainingDay.phase());
		assertEquals(0.0f, selfSustainingDay.heatDamage());
		assertEquals(0.0f, selfSustainingDay.coldDamage());
		assertFalse(selfSustainingDay.applyIgnition());
		assertFalse(selfSustainingDay.applyHypothermiaSlowness());
		assertEquals(24.0f, selfSustainingDay.ambientCelsius(), 0.5f);

		ResourceLocation overworldId = ResourceLocation.withDefaultNamespace("overworld");
		ResourceLocation marsId = ResourceLocation.fromNamespaceAndPath("galacticpurpose", "mars");
		assertTrue(ExoNutritionRules.isHarshCropEnvironment(overworldId, CollapsePhase.TERMINAL, false, true, StellarStage.NEW_STAR_IGNITED));
		assertFalse(ExoNutritionRules.isHarshCropEnvironment(overworldId, CollapsePhase.TERMINAL, false, true, StellarStage.EARTH_SELF_SUSTAINING));
		assertFalse(ExoNutritionRules.isHarshCropEnvironment(marsId, CollapsePhase.TERMINAL, true, true, StellarStage.NEW_STAR_IGNITED));
	}
}
