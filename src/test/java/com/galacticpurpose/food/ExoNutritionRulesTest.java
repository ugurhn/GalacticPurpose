package com.galacticpurpose.food;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.climate.CollapsePhase;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExoNutritionRulesTest {

	@Test
	void blocksOpenSkyGrowthUnderOverworldTerminalAndMarsRedGiantAndHostileWorlds() {
		ResourceLocation overworld = Level.OVERWORLD.location();
		ResourceLocation mars = ResourceLocation.fromNamespaceAndPath("galacticraft", "mars");
		ResourceLocation sanctuary = GalacticPurpose.id("sanctuary");
		ResourceLocation hephaestus = GalacticPurpose.id("hephaestus_iv");
		ResourceLocation pelagia = GalacticPurpose.id("pelagia_9");
		ResourceLocation nyx = GalacticPurpose.id("nyx_0");

		assertFalse(ExoNutritionRules.isHarshCropEnvironment(overworld, CollapsePhase.STABLE, false, true));
		assertFalse(ExoNutritionRules.isHarshCropEnvironment(overworld, CollapsePhase.WARNING, false, true));
		assertTrue(ExoNutritionRules.isHarshCropEnvironment(overworld, CollapsePhase.CRITICAL, false, true));
		assertFalse(ExoNutritionRules.isHarshCropEnvironment(overworld, CollapsePhase.CRITICAL, false, false));
		assertTrue(ExoNutritionRules.isHarshCropEnvironment(overworld, CollapsePhase.TERMINAL, false, true));
		// Enclosed Overworld greenhouse roof restores farmability even in CRITICAL/TERMINAL
		assertFalse(ExoNutritionRules.isHarshCropEnvironment(overworld, CollapsePhase.TERMINAL, false, false));

		// Mars crops survive before Red Giant, fail under open Red Giant sky, survive in greenhouses
		assertFalse(ExoNutritionRules.isHarshCropEnvironment(mars, CollapsePhase.TERMINAL, false, true));
		assertTrue(ExoNutritionRules.isHarshCropEnvironment(mars, CollapsePhase.TERMINAL, true, true));
		assertFalse(ExoNutritionRules.isHarshCropEnvironment(mars, CollapsePhase.TERMINAL, true, false));

		// Hostile exoplanets block exposed open sky, allow underground greenhouses
		assertTrue(ExoNutritionRules.isHarshCropEnvironment(hephaestus, CollapsePhase.TERMINAL, true, true));
		assertTrue(ExoNutritionRules.isHarshCropEnvironment(pelagia, CollapsePhase.TERMINAL, true, true));
		assertTrue(ExoNutritionRules.isHarshCropEnvironment(nyx, CollapsePhase.TERMINAL, true, true));
		assertFalse(ExoNutritionRules.isHarshCropEnvironment(hephaestus, CollapsePhase.TERMINAL, true, false));

		// Sanctuary is always hospitable even under open sky
		assertFalse(ExoNutritionRules.isHarshCropEnvironment(sanctuary, CollapsePhase.TERMINAL, true, true));
	}
}
