package com.galacticpurpose.stellar;

/**
 * Selectable spectral classes for the newborn star ignited through the Stage 2 Star Spawner.
 */
public enum NewStarSpectrum {
	BLUE_WHITE_STAR(
		"blue_white",
		"item.galacticpurpose.star_spectrum.blue_white",
		0xFFDBEAFE, 0xFF60A5FA,
		0.92f, 0.96f, 1.06f
	),
	GOLDEN_MAIN_SEQUENCE(
		"golden",
		"item.galacticpurpose.star_spectrum.golden",
		0xFFFFF4C4, 0xFFFACC15,
		1.00f, 0.99f, 0.95f
	),
	CYAN_EXOTIC_STAR(
		"cyan_exotic",
		"item.galacticpurpose.star_spectrum.cyan_exotic",
		0xFFCFFAFE, 0xFF22D3EE,
		0.88f, 1.03f, 1.05f
	);

	private final String id;
	private final String translationKey;
	private final int coreRgb;
	private final int coronaRgb;
	private final float skyTintR;
	private final float skyTintG;
	private final float skyTintB;

	NewStarSpectrum(
		String id,
		String translationKey,
		int coreRgb,
		int coronaRgb,
		float skyTintR,
		float skyTintG,
		float skyTintB
	) {
		this.id = id;
		this.translationKey = translationKey;
		this.coreRgb = coreRgb;
		this.coronaRgb = coronaRgb;
		this.skyTintR = skyTintR;
		this.skyTintG = skyTintG;
		this.skyTintB = skyTintB;
	}

	public String id() {
		return this.id;
	}

	public String translationKey() {
		return this.translationKey;
	}

	public int coreRgb() {
		return this.coreRgb;
	}

	public int coronaRgb() {
		return this.coronaRgb;
	}

	public float skyTintR() {
		return this.skyTintR;
	}

	public float skyTintG() {
		return this.skyTintG;
	}

	public float skyTintB() {
		return this.skyTintB;
	}

	public NewStarSpectrum next() {
		NewStarSpectrum[] all = values();
		return all[(this.ordinal() + 1) % all.length];
	}

	public static NewStarSpectrum byOrdinal(int ordinal) {
		NewStarSpectrum[] all = values();
		if (ordinal < 0 || ordinal >= all.length) {
			return BLUE_WHITE_STAR;
		}
		return all[ordinal];
	}
}
