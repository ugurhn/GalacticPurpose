package com.galacticpurpose.stellar;

/**
 * Galactic progression phases for removing the dying Red Giant into the Deep Void
 * and birthing/stabilizing a newborn main-sequence star above Earth.
 */
public enum StellarStage {
	DYING_RED_GIANT,
	VOID_TRANSIT_LOCKED,
	SOLAR_VOIDED_DARKNESS,
	NEW_STAR_IGNITED,
	EARTH_SELF_SUSTAINING;

	public static StellarStage byOrdinal(int ordinal) {
		StellarStage[] values = values();
		if (ordinal < 0 || ordinal >= values.length) {
			return DYING_RED_GIANT;
		}
		return values[ordinal];
	}

	public boolean isDyingSunPresent() {
		return this == DYING_RED_GIANT || this == VOID_TRANSIT_LOCKED;
	}

	public boolean isSolarVoided() {
		return this == SOLAR_VOIDED_DARKNESS;
	}

	public boolean hasNewStar() {
		return this == NEW_STAR_IGNITED || this == EARTH_SELF_SUSTAINING;
	}

	public boolean isSelfSustaining() {
		return this == EARTH_SELF_SUSTAINING;
	}
}
