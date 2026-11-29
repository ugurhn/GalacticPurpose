package com.galacticpurpose.entity;

import com.galacticpurpose.wormhole.ExoplanetRoute;
import net.minecraft.resources.ResourceLocation;

/**
 * Pure progression & combat rules for the 3+1 Tiered Guardians protecting Galactic Purpose's worlds.
 */
public final class BossProgressionRules {
	public enum BossTier {
		MARTIAN_DUST_LEVIATHAN(
			"martian_dust_leviathan", 0, 280.0, 11.0, 12.0, 0.28,
			"martian_magneto_core", "lead_ingot", 6
		),
		IGNIS_FOUNDRY_WARDEN(
			"ignis_foundry_warden", 1, 340.0, 13.0, 14.0, 0.29,
			"fusion_core", "ignis_ingot", 5
		),
		CHARYBDIS_LEVIATHAN(
			"charybdis_leviathan", 2, 460.0, 15.0, 12.0, 0.33,
			"bio_stabilizer", "abyssal_scale", 4
		),
		ORPHEUS_SINGULARITY_SENTINEL(
			"orpheus_singularity_sentinel", 3, 580.0, 17.0, 15.0, 0.31,
			"singularity_lens", "quantum_crystal", 5
		),
		EREBUS_ARK_COLOSSUS(
			"erebus_ark_colossus", 4, 820.0, 22.0, 18.0, 0.28,
			"stellar_singularity_matrix", "aetherium_crystal", 6
		);

		private final String id;
		private final int tierRank;
		private final double maxHealth;
		private final double attackDamage;
		private final double armor;
		private final double moveSpeed;
		private final String primaryDropId;
		private final String bonusDropId;
		private final int bonusCount;

		BossTier(
			String id, int tierRank, double maxHealth, double attackDamage, double armor, double moveSpeed,
			String primaryDropId, String bonusDropId, int bonusCount
		) {
			this.id = id;
			this.tierRank = tierRank;
			this.maxHealth = maxHealth;
			this.attackDamage = attackDamage;
			this.armor = armor;
			this.moveSpeed = moveSpeed;
			this.primaryDropId = primaryDropId;
			this.bonusDropId = bonusDropId;
			this.bonusCount = bonusCount;
		}

		public String id() {
			return this.id;
		}

		public int tierRank() {
			return this.tierRank;
		}

		public double maxHealth() {
			return this.maxHealth;
		}

		public double attackDamage() {
			return this.attackDamage;
		}

		public double armor() {
			return this.armor;
		}

		public double moveSpeed() {
			return this.moveSpeed;
		}

		public String primaryDropId() {
			return this.primaryDropId;
		}

		public String bonusDropId() {
			return this.bonusDropId;
		}

		public int bonusCount() {
			return this.bonusCount;
		}
	}

	private BossProgressionRules() {
	}

	public static BossTier bossForDimension(ResourceLocation dimId) {
		if (dimId != null && dimId.getPath().contains("mars")) {
			return BossTier.MARTIAN_DUST_LEVIATHAN;
		}
		ExoplanetRoute route = ExoplanetRoute.fromDimensionId(dimId);
		if (route == null) {
			return null;
		}
		return switch (route) {
			case HEPHAESTUS_IV -> BossTier.IGNIS_FOUNDRY_WARDEN;
			case PELAGIA_9 -> BossTier.CHARYBDIS_LEVIATHAN;
			case NYX_0 -> BossTier.ORPHEUS_SINGULARITY_SENTINEL;
			case SANCTUARY -> BossTier.EREBUS_ARK_COLOSSUS;
		};
	}

	public static boolean isEnragedPhase(double currentHp, double maxHp) {
		return maxHp > 0.0 && (currentHp / maxHp) <= 0.50;
	}
}
