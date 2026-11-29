package com.galacticpurpose.progression;

import com.galacticpurpose.stellar.StellarStage;
import com.galacticpurpose.wormhole.ExoplanetRoute;

/**
 * Pure-logic bitmask tracking a player's story milestones across all 6 Acts of Galactic Purpose,
 * computing the exact current Act, completion badges, and context-aware Next Objective.
 */
public final class MissionProgress {
	public static final int BIT_LEAD_FOUND = 1 << 0;
	public static final int BIT_THERMAL_SUIT = 1 << 1;
	public static final int BIT_SHIP_BUILT = 1 << 2;
	public static final int BIT_MARS_VISITED = 1 << 3;
	public static final int BIT_MARS_TERRAFORMED = 1 << 4;
	public static final int BIT_SHELTER_OR_LEAD_SUIT = 1 << 5;
	public static final int BIT_TELESCOPE_SCANNED = 1 << 6;
	public static final int BIT_WORMHOLE_OPENED = 1 << 7;
	public static final int BIT_BOSS_IGNIS = 1 << 8;
	public static final int BIT_BOSS_CHARYBDIS = 1 << 9;
	public static final int BIT_BOSS_ORPHEUS = 1 << 10;
	public static final int BIT_QUANTUM_CORE = 1 << 11;
	public static final int BIT_SANCTUARY_VISITED = 1 << 12;
	public static final int BIT_AETHER_REACTOR = 1 << 13;
	public static final int BIT_BOSS_COLOSSUS = 1 << 14;
	public static final int BIT_SUN_EXILED = 1 << 15;
	public static final int BIT_NEW_STAR_IGNITED = 1 << 16;
	public static final int BIT_EARTH_RESTORED = 1 << 17;

	public static final int ALL_THREE_GUARDIANS = BIT_BOSS_IGNIS | BIT_BOSS_CHARYBDIS | BIT_BOSS_ORPHEUS;

	public enum ActStatus {
		UPCOMING,
		ACTIVE,
		COMPLETED
	}

	/**
	 * Resolved objective for HUD & Codex display.
	 *
	 * @param actNumber      1..6 active story act
	 * @param translationKey i18n key
	 * @param argKey         optional translation key for first %s placeholder (e.g. next planet name), or null
	 * @param progressCount  optional numeric count for %s placeholder (e.g. 0..3 guardians), or -1 if unused
	 */
	public record Objective(int actNumber, String translationKey, String argKey, int progressCount) {
	}

	private MissionProgress() {
	}

	public static boolean has(int flags, int bit) {
		return (flags & bit) == bit;
	}

	public static int guardianDefeatCount(int flags) {
		int c = 0;
		if (has(flags, BIT_BOSS_IGNIS)) c++;
		if (has(flags, BIT_BOSS_CHARYBDIS)) c++;
		if (has(flags, BIT_BOSS_ORPHEUS)) c++;
		return c;
	}

	public static ExoplanetRoute nextUndefeatedGuardianRoute(int flags) {
		if (!has(flags, BIT_BOSS_IGNIS)) {
			return ExoplanetRoute.HEPHAESTUS_IV;
		}
		if (!has(flags, BIT_BOSS_CHARYBDIS)) {
			return ExoplanetRoute.PELAGIA_9;
		}
		if (!has(flags, BIT_BOSS_ORPHEUS)) {
			return ExoplanetRoute.NYX_0;
		}
		return ExoplanetRoute.SANCTUARY;
	}

	/**
	 * Resolves the exact granular next objective based on persisted player milestones, current dimension,
	 * Mars Red Giant status, and global Stellar Engineering stage.
	 */
	public static Objective resolveObjective(
		int flags,
		boolean inOverworld,
		boolean inMars,
		boolean marsRedGiant,
		boolean inExoplanet,
		ExoplanetRoute currentExoRoute,
		StellarStage stellarStage
	) {
		StellarStage stage = stellarStage != null ? stellarStage : StellarStage.DYING_RED_GIANT;
		if (stage == StellarStage.EARTH_SELF_SUSTAINING || has(flags, BIT_EARTH_RESTORED)) {
			return new Objective(6, "objective.galacticpurpose.completed", null, -1);
		}
		if (stage == StellarStage.NEW_STAR_IGNITED || has(flags, BIT_NEW_STAR_IGNITED)) {
			if (!inOverworld) {
				return new Objective(6, "objective.galacticpurpose.return_to_earth", null, -1);
			}
			return new Objective(6, "objective.galacticpurpose.restore_earth", null, -1);
		}
		if (stage == StellarStage.SOLAR_VOIDED_DARKNESS || has(flags, BIT_SUN_EXILED)) {
			return new Objective(6, "objective.galacticpurpose.ignite_new_star", null, -1);
		}
		if (stage == StellarStage.VOID_TRANSIT_LOCKED || has(flags, BIT_BOSS_COLOSSUS)) {
			return new Objective(6, "objective.galacticpurpose.exile_dying_sun", null, -1);
		}
		if (has(flags, BIT_SANCTUARY_VISITED) || (inExoplanet && currentExoRoute == ExoplanetRoute.SANCTUARY)) {
			if (!has(flags, BIT_AETHER_REACTOR)) {
				return new Objective(6, "objective.galacticpurpose.build_aether_reactor", null, -1);
			}
			return new Objective(6, "objective.galacticpurpose.sanctuary_colossus", null, -1);
		}
		if (has(flags, BIT_QUANTUM_CORE)) {
			return new Objective(5, "objective.galacticpurpose.open_sanctuary", null, -1);
		}
		int guardians = guardianDefeatCount(flags);
		if (guardians >= 3) {
			return new Objective(5, "objective.galacticpurpose.craft_quantum_core", null, 3);
		}
		if (inExoplanet && currentExoRoute != null && currentExoRoute != ExoplanetRoute.SANCTUARY) {
			if (currentExoRoute == ExoplanetRoute.HEPHAESTUS_IV && !has(flags, BIT_BOSS_IGNIS)) {
				return new Objective(5, "objective.galacticpurpose.boss_hephaestus", null, guardians);
			}
			if (currentExoRoute == ExoplanetRoute.PELAGIA_9 && !has(flags, BIT_BOSS_CHARYBDIS)) {
				return new Objective(5, "objective.galacticpurpose.boss_pelagia", null, guardians);
			}
			if (currentExoRoute == ExoplanetRoute.NYX_0 && !has(flags, BIT_BOSS_ORPHEUS)) {
				return new Objective(5, "objective.galacticpurpose.boss_nyx", null, guardians);
			}
			return new Objective(5, "objective.galacticpurpose.planet_done_return", null, guardians);
		}
		if (has(flags, BIT_WORMHOLE_OPENED) || guardians > 0) {
			ExoplanetRoute next = nextUndefeatedGuardianRoute(flags);
			return new Objective(5, "objective.galacticpurpose.hunt_guardians", next.translationKey(), guardians);
		}
		if (has(flags, BIT_TELESCOPE_SCANNED)) {
			return new Objective(4, "objective.galacticpurpose.build_wormhole", null, -1);
		}
		if (marsRedGiant || has(flags, BIT_MARS_TERRAFORMED)) {
			if (!has(flags, BIT_SHELTER_OR_LEAD_SUIT)) {
				return new Objective(3, "objective.galacticpurpose.mars_shelter", null, -1);
			}
			return new Objective(3, "objective.galacticpurpose.mars_telescope", null, -1);
		}
		if (inMars || has(flags, BIT_MARS_VISITED)) {
			return new Objective(2, "objective.galacticpurpose.mars_terraform", null, -1);
		}
		if (!has(flags, BIT_LEAD_FOUND)) {
			return new Objective(1, "objective.galacticpurpose.earth_mine_lead", null, -1);
		}
		if (!has(flags, BIT_THERMAL_SUIT)) {
			return new Objective(1, "objective.galacticpurpose.earth_craft_suit", null, -1);
		}
		if (!has(flags, BIT_SHIP_BUILT)) {
			return new Objective(1, "objective.galacticpurpose.earth_build_ship", null, -1);
		}
		return new Objective(1, "objective.galacticpurpose.earth_launch_mars", null, -1);
	}

	/**
	 * Computes whether Act {@code actIndex} (0..5 for Acts 1..6) is COMPLETED, ACTIVE, or UPCOMING
	 * for the Codex Overview checklist.
	 */
	public static ActStatus evaluateActStatus(int actIndex, int flags, Objective currentObjective, StellarStage stellarStage) {
		StellarStage stage = stellarStage != null ? stellarStage : StellarStage.DYING_RED_GIANT;
		boolean completed = switch (actIndex) {
			case 0 -> has(flags, BIT_MARS_VISITED) || has(flags, BIT_MARS_TERRAFORMED) || has(flags, BIT_WORMHOLE_OPENED);
			case 1 -> has(flags, BIT_MARS_TERRAFORMED) || has(flags, BIT_TELESCOPE_SCANNED) || has(flags, BIT_WORMHOLE_OPENED);
			case 2 -> has(flags, BIT_TELESCOPE_SCANNED) || has(flags, BIT_WORMHOLE_OPENED);
			case 3 -> has(flags, BIT_WORMHOLE_OPENED) || guardianDefeatCount(flags) > 0 || has(flags, BIT_SANCTUARY_VISITED);
			case 4 -> has(flags, BIT_SANCTUARY_VISITED) || has(flags, BIT_BOSS_COLOSSUS) || stage != StellarStage.DYING_RED_GIANT;
			case 5 -> stage == StellarStage.EARTH_SELF_SUSTAINING || has(flags, BIT_EARTH_RESTORED);
			default -> false;
		};
		if (completed) {
			return ActStatus.COMPLETED;
		}
		int activeIdx = currentObjective != null ? Math.max(0, Math.min(5, currentObjective.actNumber() - 1)) : 0;
		return actIndex == activeIdx ? ActStatus.ACTIVE : ActStatus.UPCOMING;
	}
}
