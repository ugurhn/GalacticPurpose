package com.galacticpurpose.power;

import com.galacticpurpose.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure structural schemas and validators for Overhaul 3.0 industrial multiblocks:
 * 1. Magnetosphere Spire (7x9x7 planetary dipole transmitter)
 * 2. Solar Concentrator Array (5x2x5 high-output solar array)
 * 3. Planetary Fuel Turbine (3x3x3 multi-fuel RF generator)
 */
public final class PowerMultiblockValidator {
	public record BlockRequirement(int dx, int dy, int dz, Block block) {
	}

	public record ValidationResult(boolean valid, BlockPos missingOffset, String expectedBlockKey) {
		public static final ValidationResult VALID = new ValidationResult(true, BlockPos.ZERO, "");
	}

	public static final List<BlockRequirement> MAGNETOSPHERE_SPIRE_LAYOUT = buildMagnetosphereSpireLayout();
	public static final List<BlockRequirement> SOLAR_ARRAY_LAYOUT = buildSolarArrayLayout();
	public static final List<BlockRequirement> FUEL_TURBINE_LAYOUT = buildFuelTurbineLayout();

	private PowerMultiblockValidator() {
	}

	private static List<BlockRequirement> buildMagnetosphereSpireLayout() {
		List<BlockRequirement> list = new ArrayList<>();
		// 1. 7x7 octagonal Lead Concrete foundation pad at y = -1
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				if (Math.abs(dx) + Math.abs(dz) <= 5) {
					list.add(new BlockRequirement(dx, -1, dz, ModBlocks.LEAD_CONCRETE));
				}
			}
		}
		// 2. 4 tall corner Stabilizer Pylon masts at (±3, 0..5, ±3)
		for (int sx : new int[]{-3, 3}) {
			for (int sz : new int[]{-3, 3}) {
				for (int dy = 0; dy <= 5; dy++) {
					list.add(new BlockRequirement(sx, dy, sz, ModBlocks.WORMHOLE_STABILIZER_PYLON));
				}
			}
		}
		// 3. 4 cardinal Copper Induction Coil columns at (±2, 0..3, 0) and (0, 0..3, ±2)
		int[][] cardinals = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}};
		for (int[] c : cardinals) {
			for (int dy = 0; dy <= 3; dy++) {
				list.add(new BlockRequirement(c[0], dy, c[1], Blocks.COPPER_BLOCK));
			}
		}
		// 4. Upper Iron Dipole Crown Ring at y = 6
		for (int sx : new int[]{-3, 3}) {
			for (int sz : new int[]{-3, 3}) {
				list.add(new BlockRequirement(sx, 6, sz, Blocks.IRON_BLOCK));
			}
		}
		for (int sx : new int[]{-2, 2}) {
			for (int sz : new int[]{-2, 2}) {
				list.add(new BlockRequirement(sx, 6, sz, Blocks.IRON_BLOCK));
			}
		}
		list.add(new BlockRequirement(3, 6, 0, Blocks.IRON_BLOCK));
		list.add(new BlockRequirement(-3, 6, 0, Blocks.IRON_BLOCK));
		list.add(new BlockRequirement(0, 6, 3, Blocks.IRON_BLOCK));
		list.add(new BlockRequirement(0, 6, -3, Blocks.IRON_BLOCK));

		// 5. Sky-Lens Emitter Ring at y = 7 surrounding open central beam throat (0, 7, 0)
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) {
					continue;
				}
				list.add(new BlockRequirement(dx, 7, dz, ModBlocks.LEADED_GLASS));
			}
		}
		return List.copyOf(list);
	}

	private static List<BlockRequirement> buildSolarArrayLayout() {
		List<BlockRequirement> list = new ArrayList<>();
		// y = 0: 5x5 reinforced busbar chassis around Core (0,0,0)
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (dx == 0 && dz == 0) {
					continue;
				}
				int ax = Math.abs(dx);
				int az = Math.abs(dz);
				if (ax == 2 && az == 2) {
					list.add(new BlockRequirement(dx, 0, dz, Blocks.IRON_BLOCK));
				} else if ((ax == 1 && az == 0) || (ax == 0 && az == 1)) {
					list.add(new BlockRequirement(dx, 0, dz, Blocks.COPPER_BLOCK));
				} else {
					list.add(new BlockRequirement(dx, 0, dz, ModBlocks.LEAD_CONCRETE));
				}
			}
		}
		// y = 1: 16-panel outer photovoltaic collector ring around open core skylight
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (Math.max(Math.abs(dx), Math.abs(dz)) == 2) {
					list.add(new BlockRequirement(dx, 1, dz, ModBlocks.SOLAR_FLUX_GENERATOR));
				}
			}
		}
		return List.copyOf(list);
	}

	private static List<BlockRequirement> buildFuelTurbineLayout() {
		List<BlockRequirement> list = new ArrayList<>();
		// y = -1: 3x3 heavy turbine base (Lead Concrete rim + Copper dynamo center)
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				Block b = (dx == 0 && dz == 0) ? Blocks.COPPER_BLOCK : ModBlocks.LEAD_CONCRETE;
				list.add(new BlockRequirement(dx, -1, dz, b));
			}
		}
		// y = 0: 4 corner structural Iron columns (leaving all 4 cardinal sides of Core open for cables!)
		for (int sx : new int[]{-1, 1}) {
			for (int sz : new int[]{-1, 1}) {
				list.add(new BlockRequirement(sx, 0, sz, Blocks.IRON_BLOCK));
			}
		}
		// y = +1: Turbine stator crown (4 Copper corners, 4 Lead Concrete manifolds, central Thruster exhaust!)
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				Block b;
				if (dx == 0 && dz == 0) {
					b = ModBlocks.STARSHIP_THRUSTER_BLOCK;
				} else if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
					b = Blocks.COPPER_BLOCK;
				} else {
					b = ModBlocks.LEAD_CONCRETE;
				}
				list.add(new BlockRequirement(dx, 1, dz, b));
			}
		}
		return List.copyOf(list);
	}

	/**
	 * Directional 9x6x9 Multiblock Starship Shipyard (Drydock Gantry) extending behind the Starship Workbench Console:
	 * - y=0: 9x9 reinforced deck (Lead Concrete rim, Light Strip beacons, Starship Grate pad, central Ship Assembly Pad)
	 * - y=1..4: 4 corner industrial gantry masts (Starship Ribbed Panel + Iron caps), open 7x4x7 interior bay
	 * - y=5: Left/right welding rails & rear crossbeam with laser emitters (top sky & front exit stay open for launch!)
	 */
	public static List<BlockRequirement> buildShipyardLayout(Direction consoleFacing) {
		Direction facing = (consoleFacing != null && consoleFacing.getAxis().isHorizontal())
			? consoleFacing
			: Direction.NORTH;
		Direction back = facing.getOpposite();
		Direction right = facing.getClockWise();
		List<BlockRequirement> list = new ArrayList<>();

		// y = 0: 9x9 Drydock Platform (side in -4..4, depth in 0..8, skipping (0,0) console itself)
		for (int depth = 0; depth <= 8; depth++) {
			for (int side = -4; side <= 4; side++) {
				if (side == 0 && depth == 0) {
					continue;
				}
				int dx = back.getStepX() * depth + right.getStepX() * side;
				int dz = back.getStepZ() * depth + right.getStepZ() * side;
				Block b;
				if (Math.abs(side) == 4 && (depth == 0 || depth == 8)) {
					b = ModBlocks.STARSHIP_LIGHT_STRIP;
				} else if (Math.abs(side) == 4 || depth == 0 || depth == 8) {
					b = ModBlocks.LEAD_CONCRETE;
				} else if (side == 0 && depth == 4) {
					b = ModBlocks.SHIP_ASSEMBLY_PAD;
				} else {
					b = ModBlocks.STARSHIP_GRATE;
				}
				list.add(new BlockRequirement(dx, 0, dz, b));
			}
		}

		// y = 1..4: 4 Corner Gantry Masts at (side=±4, depth=0 or 8)
		for (int side : new int[]{-4, 4}) {
			for (int depth : new int[]{0, 8}) {
				int dx = back.getStepX() * depth + right.getStepX() * side;
				int dz = back.getStepZ() * depth + right.getStepZ() * side;
				for (int dy = 1; dy <= 4; dy++) {
					list.add(new BlockRequirement(dx, dy, dz, dy == 4 ? Blocks.IRON_BLOCK : ModBlocks.STARSHIP_RIBBED_PANEL));
				}
			}
		}

		// y = 5: Side Welding Bridges (side=±4, depth=0..8) + Rear Gantry Arch (depth=8, side=-3..3)
		for (int side : new int[]{-4, 4}) {
			for (int depth = 0; depth <= 8; depth++) {
				int dx = back.getStepX() * depth + right.getStepX() * side;
				int dz = back.getStepZ() * depth + right.getStepZ() * side;
				Block b = (depth == 4) ? ModBlocks.STARSHIP_LIGHT_STRIP : ModBlocks.STARSHIP_HULL_PLATING;
				list.add(new BlockRequirement(dx, 5, dz, b));
			}
		}
		for (int side = -3; side <= 3; side++) {
			int dx = back.getStepX() * 8 + right.getStepX() * side;
			int dz = back.getStepZ() * 8 + right.getStepZ() * side;
			Block b = (side == 0) ? ModBlocks.STARSHIP_LIGHT_STRIP : ModBlocks.STARSHIP_HULL_PLATING;
			list.add(new BlockRequirement(dx, 5, dz, b));
		}

		return List.copyOf(list);
	}

	public static BlockPos shipyardPadCenter(BlockPos consolePos, Direction consoleFacing) {
		Direction facing = (consoleFacing != null && consoleFacing.getAxis().isHorizontal())
			? consoleFacing
			: Direction.NORTH;
		return consolePos.relative(facing.getOpposite(), 4);
	}

	public static ValidationResult validateShipyard(Level level, BlockPos consolePos, Direction consoleFacing) {
		return validateLayout(level, consolePos, buildShipyardLayout(consoleFacing));
	}

	public static BlockPos findShipyardConsole(Level level, BlockPos padCenterPos) {
		if (level == null || padCenterPos == null) {
			return null;
		}
		for (Direction dir : Direction.Plane.HORIZONTAL) {
			BlockPos consolePos = padCenterPos.relative(dir, 4);
			BlockState st = level.getBlockState(consolePos);
			if (st.is(ModBlocks.STARSHIP_WORKBENCH)
				&& st.hasProperty(com.galacticpurpose.block.StarshipWorkbenchBlock.FACING)
				&& st.getValue(com.galacticpurpose.block.StarshipWorkbenchBlock.FACING) == dir) {
				return consolePos;
			}
		}
		return null;
	}

	public static boolean isPartOfValidShipyard(Level level, BlockPos padCenterPos) {
		BlockPos consolePos = findShipyardConsole(level, padCenterPos);
		if (consolePos == null) {
			return false;
		}
		Direction dir = level.getBlockState(consolePos).getValue(com.galacticpurpose.block.StarshipWorkbenchBlock.FACING);
		return validateShipyard(level, consolePos, dir).valid();
	}

	public static void buildShipyard(Level level, BlockPos consolePos, Direction consoleFacing) {
		Direction facing = (consoleFacing != null && consoleFacing.getAxis().isHorizontal())
			? consoleFacing
			: Direction.NORTH;
		Direction back = facing.getOpposite();
		Direction right = facing.getClockWise();
		// Clear interior 7x5x7 hangar air volume first
		for (int depth = 1; depth <= 7; depth++) {
			for (int side = -3; side <= 3; side++) {
				int dx = back.getStepX() * depth + right.getStepX() * side;
				int dz = back.getStepZ() * depth + right.getStepZ() * side;
				for (int dy = 1; dy <= 5; dy++) {
					level.setBlock(consolePos.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		}
		level.setBlock(
			consolePos,
			ModBlocks.STARSHIP_WORKBENCH.defaultBlockState()
				.setValue(com.galacticpurpose.block.StarshipWorkbenchBlock.FACING, facing),
			Block.UPDATE_ALL
		);
		for (BlockRequirement req : buildShipyardLayout(facing)) {
			level.setBlock(consolePos.offset(req.dx(), req.dy(), req.dz()), req.block().defaultBlockState(), Block.UPDATE_ALL);
		}
	}

	public static ValidationResult validateLayout(Level level, BlockPos corePos, List<BlockRequirement> layout) {
		for (BlockRequirement req : layout) {
			BlockPos checkPos = corePos.offset(req.dx(), req.dy(), req.dz());
			if (!level.getBlockState(checkPos).is(req.block())) {
				return new ValidationResult(
					false,
					new BlockPos(req.dx(), req.dy(), req.dz()),
					req.block().getDescriptionId()
				);
			}
		}
		return ValidationResult.VALID;
	}

	public static ValidationResult validateMagnetosphereSpire(Level level, BlockPos corePos) {
		return validateLayout(level, corePos, MAGNETOSPHERE_SPIRE_LAYOUT);
	}

	public static ValidationResult validateSolarArray(Level level, BlockPos corePos) {
		return validateLayout(level, corePos, SOLAR_ARRAY_LAYOUT);
	}

	public static ValidationResult validateFuelTurbine(Level level, BlockPos corePos) {
		return validateLayout(level, corePos, FUEL_TURBINE_LAYOUT);
	}
}
