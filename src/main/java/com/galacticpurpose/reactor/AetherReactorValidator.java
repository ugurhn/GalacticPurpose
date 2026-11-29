package com.galacticpurpose.reactor;

import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Pure validator and fuel/output evaluator for the 7x7x7 Magnetohydrodynamic Sanctuary Aether Reactor multiblock.
 */
public final class AetherReactorValidator {
	public static final long BASE_OUTPUT_RF_PER_TICK = 25_000L;
	public static final long BOOSTED_OUTPUT_RF_PER_TICK = 35_000L;

	public record FuelSpec(int burnTicks, long baseRfPerTick) {
	}

	public enum CoolantTier {
		NONE(0, 1, 2),
		STANDARD(120, 1, 1),
		PACKED(240, 1, 1),
		CRYOGENIC_BLUE(400, 7, 5);

		private final int burnTicks;
		private final long multiplierNum;
		private final long multiplierDen;

		CoolantTier(int burnTicks, long multiplierNum, long multiplierDen) {
			this.burnTicks = burnTicks;
			this.multiplierNum = multiplierNum;
			this.multiplierDen = multiplierDen;
		}

		public int burnTicks() {
			return this.burnTicks;
		}

		public long scaleOutput(long baseOutputRfPerTick) {
			if (baseOutputRfPerTick <= 0L) {
				return 0L;
			}
			return (baseOutputRfPerTick * this.multiplierNum) / this.multiplierDen;
		}
	}

	public record ValidationResult(boolean valid, String missingBlockKey, int relX, int relY, int relZ) {
		public static ValidationResult ok() {
			return new ValidationResult(true, "", 0, 0, 0);
		}
	}

	private AetherReactorValidator() {
	}

	public static FuelSpec evaluateFuelById(String path) {
		if (path == null) {
			return null;
		}
		return switch (path) {
			case "aetherium_crystal" -> new FuelSpec(240, BASE_OUTPUT_RF_PER_TICK);
			case "quantum_crystal" -> new FuelSpec(160, BASE_OUTPUT_RF_PER_TICK);
			case "thermium_crystal" -> new FuelSpec(120, 15_000L);
			case "exotic_bio_fuel" -> new FuelSpec(100, 10_000L);
			default -> null;
		};
	}

	public static CoolantTier evaluateCoolantById(String path) {
		if (path == null) {
			return CoolantTier.NONE;
		}
		return switch (path) {
			case "cryo_coolant_canister", "blue_ice" -> CoolantTier.CRYOGENIC_BLUE;
			case "packed_ice" -> CoolantTier.PACKED;
			case "ice", "water_bucket" -> CoolantTier.STANDARD;
			default -> CoolantTier.NONE;
		};
	}

	public static FuelSpec evaluateFuel(Item fuelItem) {
		if (fuelItem == null) {
			return null;
		}
		if (fuelItem == ModItems.AETHERIUM_CRYSTAL) {
			return evaluateFuelById("aetherium_crystal");
		}
		if (fuelItem == ModItems.QUANTUM_CRYSTAL) {
			return evaluateFuelById("quantum_crystal");
		}
		if (fuelItem == ModItems.THERMIUM_CRYSTAL) {
			return evaluateFuelById("thermium_crystal");
		}
		if (fuelItem == ModItems.EXOTIC_BIO_FUEL) {
			return evaluateFuelById("exotic_bio_fuel");
		}
		return null;
	}

	public static CoolantTier evaluateCoolant(Item coolantItem) {
		if (coolantItem == null) {
			return CoolantTier.NONE;
		}
		if (coolantItem == ModItems.CRYO_COOLANT_CANISTER || coolantItem == Items.BLUE_ICE) {
			return CoolantTier.CRYOGENIC_BLUE;
		}
		if (coolantItem == Items.PACKED_ICE) {
			return CoolantTier.PACKED;
		}
		if (coolantItem == Items.ICE || coolantItem == Items.WATER_BUCKET) {
			return CoolantTier.STANDARD;
		}
		return CoolantTier.NONE;
	}

	public static long evaluateActiveOutput(long baseOutputRfPerTick, CoolantTier tier) {
		return tier == null ? CoolantTier.NONE.scaleOutput(baseOutputRfPerTick) : tier.scaleOutput(baseOutputRfPerTick);
	}

	public static FuelSpec evaluateFuel(ItemStack stack) {
		return stack == null || stack.isEmpty() ? null : evaluateFuel(stack.getItem());
	}

	/**
	 * Validates the full 7x7x7 Ultimate MHD reactor containment around {@code corePos}.
	 */
	public static ValidationResult validate(Level level, BlockPos corePos) {
		if (level == null || corePos == null) {
			return new ValidationResult(false, "block.galacticpurpose.aether_reactor_core", 0, 0, 0);
		}
		for (int dy = -3; dy <= 3; dy++) {
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					BlockPos target = corePos.offset(dx, dy, dz);
					BlockState state = level.getBlockState(target);
					if (!matchesExpectedRole(dx, dy, dz, state)) {
						return new ValidationResult(false, expectedKey(dx, dy, dz), dx, dy, dz);
					}
				}
			}
		}
		return ValidationResult.ok();
	}

	/**
	 * Constructs a complete valid 7x7x7 Ultimate Aether Reactor centered on {@code corePos}.
	 */
	public static void buildStructure(Level level, BlockPos corePos) {
		for (int dy = -3; dy <= 3; dy++) {
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					BlockPos target = corePos.offset(dx, dy, dz);
					Block block = defaultBlockForRole(dx, dy, dz);
					level.setBlock(
						target,
						block != null ? block.defaultBlockState() : Blocks.AIR.defaultBlockState(),
						Block.UPDATE_CLIENTS
					);
				}
			}
		}
	}

	public static boolean matchesExpectedRole(int dx, int dy, int dz, BlockState state) {
		Block expected = defaultBlockForRole(dx, dy, dz);
		if (expected == null) {
			return state.isAir();
		}
		if (expected == ModBlocks.REINFORCED_VIEWPORT_GLASS) {
			return state.is(ModBlocks.REINFORCED_VIEWPORT_GLASS) || state.is(ModBlocks.ARK_TITANIUM_PLATING);
		}
		return state.is(expected);
	}

	public static Block defaultBlockForRole(int dx, int dy, int dz) {
		if (dx == 0 && dy == 0 && dz == 0) {
			return ModBlocks.AETHER_REACTOR_CORE;
		}
		int ax = Math.abs(dx);
		int ay = Math.abs(dy);
		int az = Math.abs(dz);
		int maxAbs = Math.max(ax, Math.max(ay, az));

		// Cavernous 5x5x5 plasma chamber with inner superconducting pylons & top/bottom containment coil halos
		if (maxAbs <= 2) {
			if ((ax == 2 && az == 2) || (ay == 2 && (ax == 2 || az == 2))) {
				return ModBlocks.AETHER_REACTOR_COIL;
			}
			return null;
		}

		// Outer 7x7x7 shell (maxAbs == 3)
		int boundaryAxes = (ax == 3 ? 1 : 0) + (ay == 3 ? 1 : 0) + (az == 3 ? 1 : 0);
		if (boundaryAxes >= 2) {
			return ModBlocks.ARK_TITANIUM_PLATING;
		}
		int manhattan = ax + ay + az;
		if (manhattan == 3) {
			return ModBlocks.AETHER_REACTOR_PORT;
		}
		// Axial magnetic cross-buttresses around each face port
		boolean onFaceCross = (ax == 3 && (dy == 0 || dz == 0))
			|| (ay == 3 && (dx == 0 || dz == 0))
			|| (az == 3 && (dx == 0 || dy == 0));
		if (onFaceCross) {
			return manhattan == 4 ? ModBlocks.AETHER_REACTOR_COIL : ModBlocks.ARK_TITANIUM_PLATING;
		}
		return ModBlocks.REINFORCED_VIEWPORT_GLASS;
	}

	private static String expectedKey(int dx, int dy, int dz) {
		Block def = defaultBlockForRole(dx, dy, dz);
		return def == null ? "block.minecraft.air" : def.getDescriptionId();
	}
}
