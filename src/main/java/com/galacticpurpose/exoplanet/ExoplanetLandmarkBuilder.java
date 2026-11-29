package com.galacticpurpose.exoplanet;

import com.galacticpurpose.block.BossAltarBlock;
import com.galacticpurpose.block.ExoplanetFloraBlock;
import com.galacticpurpose.block.LeadedDoorBlock;
import com.galacticpurpose.block.StarshipCargoLockerBlock;
import com.galacticpurpose.block.StarshipCargoLockerBlockEntity;
import com.galacticpurpose.entity.BossProgressionRules;
import com.galacticpurpose.entity.TieredBossEntity;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Generates grand, signature architectural ruins & research landmarks on each Erebus exoplanet
 * built out of native planet masonry, architectural stairs/slabs, pressurized airlocks, and
 * Starship Cargo Lockers housing mission relics, expedition logs, and emergency fuel caches.
 */
public final class ExoplanetLandmarkBuilder {
	public static final int LANDMARK_X = 0;
	public static final int LANDMARK_Z = -94;

	private ExoplanetLandmarkBuilder() {
	}

	public static BlockPos ensureLandmarkBuilt(ServerLevel level, ExoplanetRoute route) {
		for (int cx = (LANDMARK_X - 10) >> 4; cx <= (LANDMARK_X + 12) >> 4; cx++) {
			for (int cz = (LANDMARK_Z - 10) >> 4; cz <= (LANDMARK_Z + 10) >> 4; cz++) {
				level.getChunk(cx, cz);
			}
		}
		return switch (route) {
			case HEPHAESTUS_IV -> buildFusionForgeTower(level, LANDMARK_X, LANDMARK_Z);
			case PELAGIA_9 -> buildAbyssalResearchDome(level, LANDMARK_X, LANDMARK_Z);
			case NYX_0 -> buildQuantumObservatoryRuin(level, LANDMARK_X, LANDMARK_Z);
			case SANCTUARY -> buildSanctuaryColonyMonument(level, LANDMARK_X, LANDMARK_Z);
		};
	}

	private static BlockPos findExistingAltarBase(ServerLevel level, int lx, int lz, int altarDz, Block cornerBlock, int cornerOff) {
		int maxCheckY = level.getMaxBuildHeight() - 8;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(lx, 16, lz + altarDz);
		for (int yy = maxCheckY; yy >= 16; yy--) {
			cursor.setY(yy);
			if (level.getBlockState(cursor).is(ModBlocks.BOSS_ALTAR)) {
				BlockPos candidate = new BlockPos(lx, yy - 1, lz);
				if (level.getBlockState(candidate.offset(-cornerOff, 0, -cornerOff)).is(cornerBlock)) {
					return candidate;
				}
			}
		}
		return null;
	}

	/**
	 * Hephaestus-IV: Multi-story Ancient Fusion Forge Tower with beveled Pyroclast Brick stairs/slabs,
	 * accessible staircase up to the elevated catwalk, magma conduit pillars, and pressurized supply locker.
	 */
	private static BlockPos buildFusionForgeTower(ServerLevel level, int lx, int lz) {
		BlockPos existing = findExistingAltarBase(level, lx, lz, -3, ModBlocks.CHISELED_PYROCLAST, 5);
		if (existing != null) {
			return existing;
		}
		int y = Math.min(level.getMaxBuildHeight() - 16,
			Math.max(66, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lx, lz)));
		BlockPos base = new BlockPos(lx, y, lz);

		BlockState bricks = ModBlocks.PYROCLAST_BRICKS.defaultBlockState();
		BlockState stairsN = ModBlocks.PYROCLAST_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
		BlockState stairsS = ModBlocks.PYROCLAST_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
		BlockState slab = ModBlocks.PYROCLAST_BRICK_SLAB.defaultBlockState();
		BlockState carved = ModBlocks.CHISELED_PYROCLAST.defaultBlockState();
		BlockState pillar = ModBlocks.PYROCLAST_PILLAR.defaultBlockState();
		BlockState lamp = ModBlocks.MAGMA_CONDUIT_LAMP.defaultBlockState();
		BlockState grate = ModBlocks.STARSHIP_GRATE.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();

		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				for (int py = -12; py <= -1; py++) {
					BlockPos below = base.offset(dx, py, dz);
					if (py >= -3 || level.getBlockState(below).isAir()) {
						level.setBlock(below, bricks, Block.UPDATE_ALL);
					}
				}
				boolean edge = Math.abs(dx) == 5 || Math.abs(dz) == 5;
				level.setBlock(base.offset(dx, 0, dz), edge ? carved : bricks, Block.UPDATE_ALL);
				for (int dy = 1; dy <= 11; dy++) {
					level.setBlock(base.offset(dx, dy, dz), air, Block.UPDATE_ALL);
				}
			}
		}

		// Stepped South entry apron stairs
		for (int dx = -2; dx <= 2; dx++) {
			level.setBlock(base.offset(dx, 0, 6), stairsN, Block.UPDATE_ALL);
		}

		// 4 Corner forge towers crowned with stepped Pyroclast battlements
		for (int sx : new int[]{-5, 5}) {
			for (int sz : new int[]{-5, 5}) {
				for (int dy = 1; dy <= 9; dy++) {
					level.setBlock(base.offset(sx, dy, sz), (dy == 5 || dy == 8) ? lamp : pillar, Block.UPDATE_ALL);
				}
				level.setBlock(base.offset(sx, 10, sz), carved, Block.UPDATE_ALL);
				level.setBlock(base.offset(sx, 11, sz), slab, Block.UPDATE_ALL);
			}
		}
		for (int d = -4; d <= 4; d++) {
			if (Math.abs(d) > 1) {
				level.setBlock(base.offset(d, 1, -5), bricks, Block.UPDATE_ALL);
				level.setBlock(base.offset(d, 2, -5), slab, Block.UPDATE_ALL);
				level.setBlock(base.offset(d, 1, 5), bricks, Block.UPDATE_ALL);
				level.setBlock(base.offset(-5, 1, d), bricks, Block.UPDATE_ALL);
				level.setBlock(base.offset(5, 1, d), bricks, Block.UPDATE_ALL);
			}
			// Elevated industrial catwalk at y+5
			level.setBlock(base.offset(d, 5, -4), grate, Block.UPDATE_ALL);
			level.setBlock(base.offset(d, 5, 4), grate, Block.UPDATE_ALL);
			level.setBlock(base.offset(-4, 5, d), grate, Block.UPDATE_ALL);
			level.setBlock(base.offset(4, 5, d), grate, Block.UPDATE_ALL);
			if (Math.abs(d) >= 2) {
				level.setBlock(base.offset(d, 9, -5), bricks, Block.UPDATE_ALL);
				level.setBlock(base.offset(d, 10, -5), slab, Block.UPDATE_ALL);
				level.setBlock(base.offset(d, 9, 5), bricks, Block.UPDATE_ALL);
				level.setBlock(base.offset(d, 10, 5), slab, Block.UPDATE_ALL);
			}
		}

		// Accessible interior stairs along the East wall leading smoothly onto the Y+5 catwalk!
		for (int step = 1; step <= 4; step++) {
			level.setBlock(base.offset(4, step, 3 - step), stairsN, Block.UPDATE_ALL);
		}
		// Clear catwalk landing opening above staircase
		level.setBlock(base.offset(4, 5, 0), air, Block.UPDATE_ALL);
		level.setBlock(base.offset(4, 5, 1), air, Block.UPDATE_ALL);

		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				level.setBlock(base.offset(dx, 0, dz), (dx == 0 && dz == 0) ? lamp : carved, Block.UPDATE_ALL);
			}
		}
		level.setBlock(base.above(), ModBlocks.FUSION_RELAY_WRECKAGE.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(base.offset(0, 1, -3), ModBlocks.BOSS_ALTAR.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(base.offset(-3, 0, -3), ModBlocks.IGNIS_ORE.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(base.offset(3, 0, -3), ModBlocks.THERMAL_SHARD_ORE.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(base.offset(3, 1, 3), ModBlocks.IGNIS_ALLOY_BLOCK.defaultBlockState(), Block.UPDATE_ALL);

		placeSupplyLocker(level, base.offset(-3, 1, 3), Direction.NORTH, ModItems.EXPEDITION_LOG_1);
		spawnPerimeterGuardians(level, base, com.galacticpurpose.registry.ModEntities.BASALT_STALKER, com.galacticpurpose.registry.ModEntities.PYROCLAST_GOLEM, false);
		return base;
	}

	/**
	 * Pelagia-9: Underwater Sunken Abyssal Research Dome featuring a pressurized DRY side-airlock
	 * shelter bay (Leaded Door + Viewport Glass + Suit Charger + Cargo Locker) alongside the flooded Bio-Vent atrium!
	 */
	private static BlockPos buildAbyssalResearchDome(ServerLevel level, int lx, int lz) {
		BlockPos existing = findExistingAltarBase(level, lx, lz, -2, ModBlocks.PRESSURE_HULL_PLATING, 3);
		if (existing != null && level.getBlockState(existing.above(2)).is(ModBlocks.ABYSSAL_VENT)) {
			return existing;
		}
		int floorY = Math.max(16, Math.min(62, level.getHeight(Heightmap.Types.OCEAN_FLOOR, lx, lz)));
		BlockPos base = new BlockPos(lx, floorY, lz);

		BlockState hull = ModBlocks.PRESSURE_HULL_PLATING.defaultBlockState();
		BlockState bricks = ModBlocks.PELAGIC_BRICKS.defaultBlockState();
		BlockState slab = ModBlocks.PELAGIC_BRICK_SLAB.defaultBlockState();
		BlockState carved = ModBlocks.CARVED_PELAGIC_TILE.defaultBlockState();
		BlockState pillar = ModBlocks.PELAGIC_PILLAR.defaultBlockState();
		BlockState glass = ModBlocks.REINFORCED_VIEWPORT_GLASS.defaultBlockState();
		BlockState lamp = ModBlocks.BIOLUMINESCENT_LAMP.defaultBlockState();
		BlockState seaPod = ModBlocks.LUMINESCENT_SEA_POD.defaultBlockState().setValue(ExoplanetFloraBlock.WATERLOGGED, true);
		BlockState water = Blocks.WATER.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();

		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				int r2 = dx * dx + dz * dz;
				if (r2 > 28) continue;
				level.setBlock(base.offset(dx, -1, dz), bricks, Block.UPDATE_ALL);
				level.setBlock(base.offset(dx, 0, dz), r2 >= 18 ? hull : carved, Block.UPDATE_ALL);
				for (int dy = 1; dy <= 6; dy++) {
					double d3 = Math.sqrt(r2 + dy * dy);
					if (d3 >= 4.4 && d3 <= 5.45) {
						boolean doorway = (dy <= 2 && Math.abs(dx) <= 1 && dz > 3);
						level.setBlock(base.offset(dx, dy, dz), doorway ? water : (dy == 1 ? hull : glass), Block.UPDATE_ALL);
					} else if (d3 < 4.4) {
						level.setBlock(base.offset(dx, dy, dz), water, Block.UPDATE_ALL);
					}
				}
			}
		}

		// Adjacent Pressurized Dry Research Airlock Pod on East wing (dx=+5..+9, dz=-2..+2)
		for (int dx = 5; dx <= 9; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				level.setBlock(base.offset(dx, -1, dz), bricks, Block.UPDATE_ALL);
				level.setBlock(base.offset(dx, 0, dz), hull, Block.UPDATE_ALL);
				for (int dy = 1; dy <= 4; dy++) {
					boolean wall = (dx == 5 || dx == 9 || Math.abs(dz) == 2 || dy == 4);
					if (dx == 5 && dz == 0 && (dy == 1 || dy == 2)) {
						// Airlock door entry from dome
						continue;
					}
					if (wall) {
						boolean win = (dy == 2 && (dx == 7 || (dx == 9 && dz == 0))) || (dy == 4 && dx == 7 && dz == 0);
						level.setBlock(base.offset(dx, dy, dz), win ? glass : hull, Block.UPDATE_ALL);
					} else {
						level.setBlock(base.offset(dx, dy, dz), air, Block.UPDATE_ALL);
					}
				}
			}
		}
		// Sealed Leaded Airlock Door separating flooded atrium from dry refuge chamber
		BlockState doorLower = ModBlocks.LEADED_DOOR.defaultBlockState()
			.setValue(LeadedDoorBlock.FACING, Direction.EAST)
			.setValue(LeadedDoorBlock.HALF, DoubleBlockHalf.LOWER);
		BlockState doorUpper = doorLower.setValue(LeadedDoorBlock.HALF, DoubleBlockHalf.UPPER);
		level.setBlock(base.offset(5, 1, 0), doorLower, Block.UPDATE_ALL);
		level.setBlock(base.offset(5, 2, 0), doorUpper, Block.UPDATE_ALL);
		level.setBlock(base.offset(7, 3, 0), lamp, Block.UPDATE_ALL);
		level.setBlock(base.offset(8, 1, 1), ModBlocks.SUIT_CHARGER.defaultBlockState(), Block.UPDATE_ALL);
		placeSupplyLocker(level, base.offset(8, 1, -1), Direction.WEST, ModItems.EXPEDITION_LOG_2);

		// 4 glowing oceanic support columns + central Bio-Vent pedestal + glowing Sea Pods
		for (int sx : new int[]{-3, 3}) {
			for (int sz : new int[]{-3, 3}) {
				level.setBlock(base.offset(sx, 1, sz), pillar, Block.UPDATE_ALL);
				level.setBlock(base.offset(sx, 2, sz), lamp, Block.UPDATE_ALL);
				level.setBlock(base.offset(sx, 3, sz), pillar, Block.UPDATE_ALL);
			}
		}
		// Keep (-5,0,0) explicitly Pressure Hull Plating for dome rim integrity
		level.setBlock(base.offset(-5, 0, 0), hull, Block.UPDATE_ALL);
		level.setBlock(base.offset(-6, 0, 0), slab, Block.UPDATE_ALL);
		level.setBlock(base.above(), bricks, Block.UPDATE_ALL);
		level.setBlock(base.above(2), ModBlocks.ABYSSAL_VENT.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(base.offset(0, 1, -2), ModBlocks.BOSS_ALTAR.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(base.offset(-2, 1, 0), seaPod, Block.UPDATE_ALL);
		level.setBlock(base.offset(2, 1, 0), seaPod, Block.UPDATE_ALL);
		spawnPerimeterGuardians(level, base, com.galacticpurpose.registry.ModEntities.ABYSSAL_LURKER, com.galacticpurpose.registry.ModEntities.ABYSSAL_LURKER, true);
		return base;
	}

	/**
	 * Nyx-0: Fractured Cryo-Quantum Observatory Ruin with beveled Cryo Brick dome ribs,
	 * crystalline monolith spires, and pressurized supply locker.
	 */
	private static BlockPos buildQuantumObservatoryRuin(ServerLevel level, int lx, int lz) {
		BlockPos existing = findExistingAltarBase(level, lx, lz, -3, ModBlocks.ZERO_K_PLATING, 5);
		if (existing != null) {
			return existing;
		}
		int y = Math.min(level.getMaxBuildHeight() - 14,
			Math.max(60, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lx, lz)));
		BlockPos base = new BlockPos(lx, y, lz);

		BlockState bricks = ModBlocks.CRYO_BRICKS.defaultBlockState();
		BlockState stairsN = ModBlocks.CRYO_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
		BlockState slab = ModBlocks.CRYO_BRICK_SLAB.defaultBlockState();
		BlockState carved = ModBlocks.CARVED_CRYO_TILE.defaultBlockState();
		BlockState pillar = ModBlocks.CRYO_PILLAR.defaultBlockState();
		BlockState plating = ModBlocks.ZERO_K_PLATING.defaultBlockState();
		BlockState lamp = ModBlocks.VOID_CRYSTAL_LAMP.defaultBlockState();
		BlockState spire = ModBlocks.FROZEN_QUANTUM_SPIRE.defaultBlockState();
		BlockState glass = ModBlocks.REINFORCED_VIEWPORT_GLASS.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();

		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				for (int py = -12; py <= -1; py++) {
					BlockPos below = base.offset(dx, py, dz);
					if (py >= -3 || level.getBlockState(below).isAir()) {
						level.setBlock(below, bricks, Block.UPDATE_ALL);
					}
				}
				boolean ring = Math.abs(dx) == 5 || Math.abs(dz) == 5;
				level.setBlock(base.offset(dx, 0, dz), ring ? plating : carved, Block.UPDATE_ALL);
				for (int dy = 1; dy <= 10; dy++) {
					level.setBlock(base.offset(dx, dy, dz), air, Block.UPDATE_ALL);
				}
			}
		}
		for (int dx = -2; dx <= 2; dx++) {
			level.setBlock(base.offset(dx, 0, 6), stairsN, Block.UPDATE_ALL);
		}

		for (int sx : new int[]{-5, 5}) {
			for (int sz : new int[]{-5, 5}) {
				for (int dy = 1; dy <= 7; dy++) {
					level.setBlock(base.offset(sx, dy, sz), dy == 4 ? lamp : pillar, Block.UPDATE_ALL);
				}
				level.setBlock(base.offset(sx, 8, sz), spire, Block.UPDATE_ALL);
			}
		}
		// Shattered geodesic observatory ribs curving overhead
		for (int d = -4; d <= 4; d++) {
			if (Math.abs(d) >= 2) {
				level.setBlock(base.offset(d, 7, -5), bricks, Block.UPDATE_ALL);
				level.setBlock(base.offset(d, 8, -4), slab, Block.UPDATE_ALL);
				level.setBlock(base.offset(d, 7, 5), bricks, Block.UPDATE_ALL);
			}
			if (Math.abs(d) == 3) {
				level.setBlock(base.offset(d, 9, -3), glass, Block.UPDATE_ALL);
				level.setBlock(base.offset(d, 9, 3), glass, Block.UPDATE_ALL);
			}
		}

		level.setBlock(base.above(), plating, Block.UPDATE_ALL);
		level.setBlock(base.above(2), ModBlocks.CRYO_BEACON.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(base.offset(0, 1, -3), ModBlocks.BOSS_ALTAR.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(base.offset(2, 1, 0), ModBlocks.QUANTUM_CRYSTAL_ORE.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(base.offset(-2, 1, 0), ModBlocks.QUANTUM_CRYSTAL_ORE.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(base.offset(0, 1, -2), ModBlocks.QUANTUM_CRYSTAL_ORE.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(base.offset(2, 2, 0), spire, Block.UPDATE_ALL);
		level.setBlock(base.offset(-2, 2, 0), spire, Block.UPDATE_ALL);

		placeSupplyLocker(level, base.offset(0, 1, 3), Direction.NORTH, ModItems.EXPEDITION_LOG_3);
		spawnPerimeterGuardians(level, base, com.galacticpurpose.registry.ModEntities.CRYO_PHASE_WISP, com.galacticpurpose.registry.ModEntities.VOID_CRAWLER, false);
		return base;
	}

	/**
	 * Sanctuary: Sunlit New Home Colony Amphitheater crafted with Sanctuary Bricks, Stairs/Slabs,
	 * Ark Titanium colonnade, Aether Lanterns, and Sanctuary Blossoms.
	 */
	private static BlockPos buildSanctuaryColonyMonument(ServerLevel level, int lx, int lz) {
		BlockPos existing = findExistingAltarBase(level, lx, lz, -2, ModBlocks.ARK_TITANIUM_PLATING, 4);
		if (existing != null) {
			return existing;
		}
		int y = Math.min(level.getMaxBuildHeight() - 12,
			Math.max(66, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lx, lz)));
		BlockPos base = new BlockPos(lx, y, lz);

		BlockState bricks = ModBlocks.SANCTUARY_BRICKS.defaultBlockState();
		BlockState stairsN = ModBlocks.SANCTUARY_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
		BlockState stairsS = ModBlocks.SANCTUARY_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
		BlockState stairsE = ModBlocks.SANCTUARY_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
		BlockState stairsW = ModBlocks.SANCTUARY_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
		BlockState slab = ModBlocks.SANCTUARY_BRICK_SLAB.defaultBlockState();
		BlockState carved = ModBlocks.CARVED_SANCTUARY_STONE.defaultBlockState();
		BlockState pillar = ModBlocks.SANCTUARY_PILLAR.defaultBlockState();
		BlockState titanium = ModBlocks.ARK_TITANIUM_PLATING.defaultBlockState();
		BlockState lantern = ModBlocks.AETHER_LANTERN.defaultBlockState();
		BlockState blossom = ModBlocks.SANCTUARY_BLOSSOM.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();

		for (int dx = -5; dx <= 5; dx++) {
			for (int dz = -5; dz <= 5; dz++) {
				for (int py = -2; py <= -1; py++) {
					level.setBlock(base.offset(dx, py, dz), bricks, Block.UPDATE_ALL);
				}
				for (int dy = 1; dy <= 8; dy++) {
					level.setBlock(base.offset(dx, dy, dz), air, Block.UPDATE_ALL);
				}
				if (Math.abs(dx) <= 4 && Math.abs(dz) <= 4) {
					boolean border = Math.abs(dx) == 4 || Math.abs(dz) == 4;
					level.setBlock(base.offset(dx, 0, dz), border ? titanium : carved, Block.UPDATE_ALL);
				} else {
					// Outer amphitheater stepped stair skirt!
					BlockState skirt = slab;
					if (dz == 5 && Math.abs(dx) <= 4) skirt = stairsN;
					else if (dz == -5 && Math.abs(dx) <= 4) skirt = stairsS;
					else if (dx == -5 && Math.abs(dz) <= 4) skirt = stairsE;
					else if (dx == 5 && Math.abs(dz) <= 4) skirt = stairsW;
					level.setBlock(base.offset(dx, 0, dz), skirt, Block.UPDATE_ALL);
				}
			}
		}

		for (int sx : new int[]{-4, 4}) {
			for (int sz : new int[]{-4, 4}) {
				for (int dy = 1; dy <= 5; dy++) {
					level.setBlock(base.offset(sx, dy, sz), dy == 5 ? lantern : pillar, Block.UPDATE_ALL);
				}
				level.setBlock(base.offset(sx, 6, sz), slab, Block.UPDATE_ALL);
			}
		}
		// Graceful top lintel arches framing North/West/East approaches
		for (int d = -3; d <= 3; d++) {
			level.setBlock(base.offset(d, 5, -4), Math.abs(d) == 2 ? lantern : slab.setValue(SlabBlock.TYPE, SlabType.TOP), Block.UPDATE_ALL);
		}
		level.setBlock(base.above(1), titanium, Block.UPDATE_ALL);
		level.setBlock(base.above(2), carved, Block.UPDATE_ALL);
		level.setBlock(base.above(3), lantern, Block.UPDATE_ALL);
		level.setBlock(base.offset(0, 1, -2), ModBlocks.BOSS_ALTAR.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(base.offset(-2, 1, 0), blossom, Block.UPDATE_ALL);
		level.setBlock(base.offset(2, 1, 0), blossom, Block.UPDATE_ALL);

		placeSupplyLocker(level, base.offset(0, 1, 2), Direction.NORTH, ModItems.EXPEDITION_LOG_4);
		return base;
	}

	private static void placeSupplyLocker(ServerLevel level, BlockPos pos, Direction facing, net.minecraft.world.item.Item logItem) {
		level.setBlock(
			pos,
			ModBlocks.STARSHIP_CARGO_LOCKER.defaultBlockState().setValue(StarshipCargoLockerBlock.FACING, facing),
			Block.UPDATE_ALL
		);
		BlockEntity be = level.getBlockEntity(pos);
		if (be instanceof StarshipCargoLockerBlockEntity locker) {
			locker.setItem(0, new ItemStack(logItem));
			locker.setItem(1, new ItemStack(ModItems.STARSHIP_FUEL_CELL, 2));
			locker.setItem(2, new ItemStack(ModItems.LEAD_ENERGY_CELL, 1));
			locker.setItem(3, new ItemStack(ModItems.EXOTIC_BIO_FUEL, 2));
			locker.setChanged();
		}
	}

	/**
	 * Builds the Martian Magnetic Fault Monolith at (0, -72) on Mars housing the Boss Altar
	 * to awaken the subterranean Martian Dust Leviathan (dropping Martian Magneto-Cores).
	 */
	public static BlockPos ensureMarsMonolithBuilt(ServerLevel marsLevel) {
		int lx = 0;
		int lz = -72;
		for (int cx = (lx - 8) >> 4; cx <= (lx + 8) >> 4; cx++) {
			for (int cz = (lz - 8) >> 4; cz <= (lz + 8) >> 4; cz++) {
				marsLevel.getChunk(cx, cz);
			}
		}
		BlockPos existing = findExistingAltarBase(marsLevel, lx, lz, -2, ModBlocks.MARS_DUST_BRICKS, 4);
		if (existing != null) {
			return existing;
		}
		int y = Math.min(marsLevel.getMaxBuildHeight() - 16,
			Math.max(58, marsLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lx, lz)));
		BlockPos base = new BlockPos(lx, y, lz);

		BlockState bricks = ModBlocks.MARS_DUST_BRICKS.defaultBlockState();
		BlockState basalt = ModBlocks.MARS_BASALT.defaultBlockState();
		BlockState lamp = ModBlocks.MAGMA_CONDUIT_LAMP.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();

		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				for (int py = -8; py <= -1; py++) {
					BlockPos p = base.offset(dx, py, dz);
					if (py >= -2 || marsLevel.getBlockState(p).isAir()) {
						marsLevel.setBlock(p, basalt, Block.UPDATE_ALL);
					}
				}
				boolean border = Math.abs(dx) == 4 || Math.abs(dz) == 4;
				marsLevel.setBlock(base.offset(dx, 0, dz), border ? bricks : basalt, Block.UPDATE_ALL);
				for (int dy = 1; dy <= 7; dy++) {
					marsLevel.setBlock(base.offset(dx, dy, dz), air, Block.UPDATE_ALL);
				}
			}
		}
		for (int sx : new int[]{-4, 4}) {
			for (int sz : new int[]{-4, 4}) {
				for (int dy = 1; dy <= 5; dy++) {
					marsLevel.setBlock(base.offset(sx, dy, sz), dy == 5 ? lamp : bricks, Block.UPDATE_ALL);
				}
			}
		}
		marsLevel.setBlock(base.offset(0, 1, -2), ModBlocks.BOSS_ALTAR.defaultBlockState(), Block.UPDATE_ALL);
		placeSupplyLocker(marsLevel, base.offset(0, 1, 3), Direction.NORTH, ModItems.MISSION_CODEX);
		spawnPerimeterGuardians(marsLevel, base, com.galacticpurpose.registry.ModEntities.DUST_BURROWER, com.galacticpurpose.registry.ModEntities.DUST_BURROWER, false);
		return base;
	}

	/**
	 * Populates an outer dungeon defense garrison around planetary ruins so players fight through
	 * native planetary guardians before activating the inner Boss Altar.
	 */
	private static <A extends net.minecraft.world.entity.Mob, B extends net.minecraft.world.entity.Mob> void spawnPerimeterGuardians(
		ServerLevel level,
		BlockPos base,
		net.minecraft.world.entity.EntityType<A> primary,
		net.minecraft.world.entity.EntityType<B> elite,
		boolean underwater
	) {
		int[][] spots = {{0, 8}, {-8, 6}, {8, 6}, {0, 14}};
		for (int i = 0; i < spots.length; i++) {
			int gx = base.getX() + spots[i][0];
			int gz = base.getZ() + spots[i][1];
			int gy = underwater
				? base.getY() + 3
				: Math.max(base.getY(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gx, gz));
			net.minecraft.world.entity.Mob mob = (i == 3 ? elite.create(level) : primary.create(level));
			if (mob != null) {
				mob.moveTo(gx + 0.5, gy + 0.2, gz + 0.5, level.random.nextFloat() * 360.0f, 0.0f);
				mob.setPersistenceRequired();
				level.addFreshEntity(mob);
			}
		}
	}
}
