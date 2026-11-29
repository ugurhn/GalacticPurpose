package com.galacticpurpose.terraforming;

/**
 * Pure NASA-grounded physics rules for Mars's 6-Sector Planetary Magnetosphere Network.
 * Placing powered Magnetosphere Towers across 6 distant Martian sectors (radius 420 blocks) restores
 * a global dipole field that deflects charged CME solar-wind radiation and halts atmospheric stripping,
 * while infrared Red Giant thermal heat still penetrates (preserving the scientific motive to reach Erebus!).
 */
public final class MarsMagnetosphereRules {
	public static final int SECTOR_COUNT = 6;
	public static final int SECTOR_RADIUS = 420;
	public static final int SECTOR_LOCK_RADIUS = 85;
	public static final int ALL_SECTORS_MASK = (1 << SECTOR_COUNT) - 1;

	/**
	 * Six evenly spaced planetary dipole anchor coordinates around Mars (0, 0) at 420-block radius.
	 */
	public static final int[][] SECTOR_COORDS = {
		{0, -420},    // Sector 1: North Pole Ridge
		{364, -210},  // Sector 2: Northeast Highlands
		{364, 210},   // Sector 3: Southeast Basin
		{0, 420},     // Sector 4: South Canyon Rim
		{-364, 210},  // Sector 5: Southwest Plateau
		{-364, -210}  // Sector 6: Northwest Caldera
	};

	private MarsMagnetosphereRules() {
	}

	/**
	 * Returns sector index 0..5 if (x, z) lies inside that sector's lock zone, or -1 otherwise.
	 */
	public static int sectorIndexForPos(int x, int z) {
		long maxDistSq = (long) SECTOR_LOCK_RADIUS * SECTOR_LOCK_RADIUS;
		for (int i = 0; i < SECTOR_COUNT; i++) {
			long dx = x - SECTOR_COORDS[i][0];
			long dz = z - SECTOR_COORDS[i][1];
			if (dx * dx + dz * dz <= maxDistSq) {
				return i;
			}
		}
		return -1;
	}

	public static int activeTowerCount(int sectorMask) {
		return Integer.bitCount(sectorMask & ALL_SECTORS_MASK);
	}

	public static float magneticShieldFraction(int sectorMask) {
		return activeTowerCount(sectorMask) / (float) SECTOR_COUNT;
	}

	/**
	 * Charged CME solar storm particle radiation multiplier: 1.00 (no shield) -> 0.15 (full 6/6 magnetosphere).
	 */
	public static float cmeRadiationMultiplier(int sectorMask) {
		return 1.0f - 0.85f * magneticShieldFraction(sectorMask);
	}

	/**
	 * Solar wind atmospheric stripping multiplier: 1.00 (0 towers) -> 0.00 (6/6 towers completely halt stripping).
	 */
	public static float atmosphereStrippingMultiplier(int sectorMask) {
		return Math.max(0.0f, 1.0f - magneticShieldFraction(sectorMask));
	}

	/**
	 * Returns the nearest unlinked sector index (0..5) from (px, pz), or -1 if all 6 sectors are online.
	 */
	public static int nearestMissingSector(int sectorMask, double px, double pz) {
		int best = -1;
		double bestDistSq = Double.MAX_VALUE;
		for (int i = 0; i < SECTOR_COUNT; i++) {
			if ((sectorMask & (1 << i)) != 0) {
				continue;
			}
			double dx = SECTOR_COORDS[i][0] - px;
			double dz = SECTOR_COORDS[i][1] - pz;
			double d2 = dx * dx + dz * dz;
			if (d2 < bestDistSq) {
				bestDistSq = d2;
				best = i;
			}
		}
		return best;
	}
}
