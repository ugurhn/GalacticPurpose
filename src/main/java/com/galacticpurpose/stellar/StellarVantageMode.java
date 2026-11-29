package com.galacticpurpose.stellar;

/**
 * Special orbital vantage stations aboard the Ranger inside galacticpurpose:orbital_transit
 * used to observe & execute Stage 1 (Solar Extraction) and Stage 2 (Star Spawner).
 */
public enum StellarVantageMode {
	NONE,
	DEEP_VOID_VANTAGE,
	EARTH_ORBIT_GENESIS;

	public static StellarVantageMode byOrdinal(int ordinal) {
		StellarVantageMode[] all = values();
		if (ordinal < 0 || ordinal >= all.length) {
			return NONE;
		}
		return all[ordinal];
	}
}
