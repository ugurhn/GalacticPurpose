package com.galacticpurpose.entity;

import com.galacticpurpose.GalacticPurpose;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BossProgressionRulesTest {

	@Test
	void mapsDimensionsToIncreasinglyPowerfulBossTiersAndProgressionDrops() {
		assertNull(BossProgressionRules.bossForDimension(Level.OVERWORLD.location()));
		BossProgressionRules.BossTier marsBoss = BossProgressionRules.bossForDimension(GalacticPurpose.id("mars"));
		assertEquals("martian_magneto_core", marsBoss.primaryDropId());

		BossProgressionRules.BossTier t1 = BossProgressionRules.bossForDimension(GalacticPurpose.id("hephaestus_iv"));
		BossProgressionRules.BossTier t2 = BossProgressionRules.bossForDimension(GalacticPurpose.id("pelagia_9"));
		BossProgressionRules.BossTier t3 = BossProgressionRules.bossForDimension(GalacticPurpose.id("nyx_0"));
		BossProgressionRules.BossTier t4 = BossProgressionRules.bossForDimension(GalacticPurpose.id("sanctuary"));

		assertEquals(1, t1.tierRank());
		assertEquals(2, t2.tierRank());
		assertEquals(3, t3.tierRank());
		assertEquals(4, t4.tierRank());

		assertTrue(t1.maxHealth() < t2.maxHealth());
		assertTrue(t2.maxHealth() < t3.maxHealth());
		assertTrue(t3.maxHealth() < t4.maxHealth());

		assertEquals("fusion_core", t1.primaryDropId());
		assertEquals("bio_stabilizer", t2.primaryDropId());
		assertEquals("singularity_lens", t3.primaryDropId());
		assertEquals("stellar_singularity_matrix", t4.primaryDropId());
	}

	@Test
	void enragedPhaseTriggersAtOrBelowFiftyPercentHp() {
		assertFalse(BossProgressionRules.isEnragedPhase(180.0, 180.0));
		assertFalse(BossProgressionRules.isEnragedPhase(91.0, 180.0));
		assertTrue(BossProgressionRules.isEnragedPhase(90.0, 180.0));
		assertTrue(BossProgressionRules.isEnragedPhase(25.0, 180.0));
	}
}
