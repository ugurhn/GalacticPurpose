package com.galacticpurpose.progression;

import com.galacticpurpose.stellar.StellarStage;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MissionProgressTest {
	@Test
	void earthOnboardingWalksPlayerStepByStepThroughAct1() {
		var s0 = MissionProgress.resolveObjective(0, true, false, false, false, null, StellarStage.DYING_RED_GIANT);
		assertEquals(1, s0.actNumber());
		assertEquals("objective.galacticpurpose.earth_mine_lead", s0.translationKey());
		assertEquals(MissionProgress.ActStatus.ACTIVE, MissionProgress.evaluateActStatus(0, 0, s0, StellarStage.DYING_RED_GIANT));
		assertEquals(MissionProgress.ActStatus.UPCOMING, MissionProgress.evaluateActStatus(1, 0, s0, StellarStage.DYING_RED_GIANT));

		int f1 = MissionProgress.BIT_LEAD_FOUND;
		assertEquals("objective.galacticpurpose.earth_craft_suit",
			MissionProgress.resolveObjective(f1, true, false, false, false, null, StellarStage.DYING_RED_GIANT).translationKey());

		int f2 = f1 | MissionProgress.BIT_THERMAL_SUIT;
		assertEquals("objective.galacticpurpose.earth_build_ship",
			MissionProgress.resolveObjective(f2, true, false, false, false, null, StellarStage.DYING_RED_GIANT).translationKey());

		int f3 = f2 | MissionProgress.BIT_SHIP_BUILT;
		assertEquals("objective.galacticpurpose.earth_launch_mars",
			MissionProgress.resolveObjective(f3, true, false, false, false, null, StellarStage.DYING_RED_GIANT).translationKey());
	}

	@Test
	void marsRedGiantGuardiansSanctuaryAndStellarRebirthResolveAccurately() {
		int marsFlags = MissionProgress.BIT_MARS_VISITED;
		var marsObj = MissionProgress.resolveObjective(marsFlags, false, true, false, false, null, StellarStage.DYING_RED_GIANT);
		assertEquals(2, marsObj.actNumber());
		assertEquals("objective.galacticpurpose.mars_terraform", marsObj.translationKey());
		assertEquals(MissionProgress.ActStatus.COMPLETED, MissionProgress.evaluateActStatus(0, marsFlags, marsObj, StellarStage.DYING_RED_GIANT));

		var shelterObj = MissionProgress.resolveObjective(marsFlags, false, true, true, false, null, StellarStage.DYING_RED_GIANT);
		assertEquals(3, shelterObj.actNumber());
		assertEquals("objective.galacticpurpose.mars_shelter", shelterObj.translationKey());

		int sheltered = marsFlags | MissionProgress.BIT_MARS_TERRAFORMED | MissionProgress.BIT_SHELTER_OR_LEAD_SUIT;
		assertEquals("objective.galacticpurpose.mars_telescope",
			MissionProgress.resolveObjective(sheltered, false, true, true, false, null, StellarStage.DYING_RED_GIANT).translationKey());

		int scanned = sheltered | MissionProgress.BIT_TELESCOPE_SCANNED;
		assertEquals("objective.galacticpurpose.build_wormhole",
			MissionProgress.resolveObjective(scanned, false, true, true, false, null, StellarStage.DYING_RED_GIANT).translationKey());

		int opened = scanned | MissionProgress.BIT_WORMHOLE_OPENED;
		var hunt1 = MissionProgress.resolveObjective(opened, false, true, true, false, null, StellarStage.DYING_RED_GIANT);
		assertEquals(5, hunt1.actNumber());
		assertEquals("objective.galacticpurpose.hunt_guardians", hunt1.translationKey());
		assertEquals(ExoplanetRoute.HEPHAESTUS_IV.translationKey(), hunt1.argKey());
		assertEquals(0, hunt1.progressCount());

		var onHeph = MissionProgress.resolveObjective(opened, false, false, false, true, ExoplanetRoute.HEPHAESTUS_IV, StellarStage.DYING_RED_GIANT);
		assertEquals("objective.galacticpurpose.boss_hephaestus", onHeph.translationKey());

		int afterIgnis = opened | MissionProgress.BIT_BOSS_IGNIS;
		var hephDone = MissionProgress.resolveObjective(afterIgnis, false, false, false, true, ExoplanetRoute.HEPHAESTUS_IV, StellarStage.DYING_RED_GIANT);
		assertEquals("objective.galacticpurpose.planet_done_return", hephDone.translationKey());
		assertEquals(1, hephDone.progressCount());

		int allThree = afterIgnis | MissionProgress.BIT_BOSS_CHARYBDIS | MissionProgress.BIT_BOSS_ORPHEUS;
		var craftQc = MissionProgress.resolveObjective(allThree, false, true, true, false, null, StellarStage.DYING_RED_GIANT);
		assertEquals("objective.galacticpurpose.craft_quantum_core", craftQc.translationKey());
		assertEquals(3, craftQc.progressCount());

		int sancFlags = allThree | MissionProgress.BIT_QUANTUM_CORE | MissionProgress.BIT_SANCTUARY_VISITED;
		assertEquals("objective.galacticpurpose.build_aether_reactor",
			MissionProgress.resolveObjective(sancFlags, false, false, false, true, ExoplanetRoute.SANCTUARY, StellarStage.DYING_RED_GIANT).translationKey());

		int reactorFlags = sancFlags | MissionProgress.BIT_AETHER_REACTOR;
		assertEquals("objective.galacticpurpose.sanctuary_colossus",
			MissionProgress.resolveObjective(reactorFlags, false, false, false, true, ExoplanetRoute.SANCTUARY, StellarStage.DYING_RED_GIANT).translationKey());

		int colossusFlags = reactorFlags | MissionProgress.BIT_BOSS_COLOSSUS;
		assertEquals("objective.galacticpurpose.exile_dying_sun",
			MissionProgress.resolveObjective(colossusFlags, false, false, false, true, ExoplanetRoute.SANCTUARY, StellarStage.DYING_RED_GIANT).translationKey());

		assertEquals("objective.galacticpurpose.ignite_new_star",
			MissionProgress.resolveObjective(colossusFlags, false, false, false, false, null, StellarStage.SOLAR_VOIDED_DARKNESS).translationKey());

		assertEquals("objective.galacticpurpose.return_to_earth",
			MissionProgress.resolveObjective(colossusFlags, false, false, false, true, ExoplanetRoute.SANCTUARY, StellarStage.NEW_STAR_IGNITED).translationKey());
		assertEquals("objective.galacticpurpose.restore_earth",
			MissionProgress.resolveObjective(colossusFlags, true, false, false, false, null, StellarStage.NEW_STAR_IGNITED).translationKey());

		var done = MissionProgress.resolveObjective(colossusFlags, true, false, false, false, null, StellarStage.EARTH_SELF_SUSTAINING);
		assertEquals("objective.galacticpurpose.completed", done.translationKey());
		assertNull(done.argKey());
		assertEquals(MissionProgress.ActStatus.COMPLETED, MissionProgress.evaluateActStatus(5, colossusFlags, done, StellarStage.EARTH_SELF_SUSTAINING));
	}
}
