package com.galacticpurpose.ship;

import com.galacticpurpose.block.SolarTelemetryMonitorBlock;
import com.galacticpurpose.block.StarshipCargoLockerBlock;
import com.galacticpurpose.block.StarshipCargoLockerBlockEntity;
import com.galacticpurpose.block.StarshipHelmBlock;
import com.galacticpurpose.block.StellarControlConsoleBlock;
import com.galacticpurpose.entity.StarshipSeatEntity;
import com.galacticpurpose.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;

/**
 * Builds the sleek walkable 11x7x21 Panoramic-Glass Interstellar Starship Deck inside
 * galacticpurpose:orbital_transit at (slot * 256, 120, 0) with beveled Starship Hull stairs/slabs,
 * oriented 3D bridge consoles, Suit Charger, Nutri-Synthesizer, Bio-Distiller, aft Cryo-Berths,
 * and live synced 27-slot Cargo Locker!
 */
public final class OrbitalShipCabinBuilder {
	public static final int CABIN_Y = 120;
	public static final int SLOT_STRIDE = 256;

	private OrbitalShipCabinBuilder() {
	}

	public static BlockPos cabinOrigin(int slotIndex) {
		return new BlockPos(slotIndex * SLOT_STRIDE, CABIN_Y, 0);
	}

	public static BlockPos cargoLockerPos(int slotIndex) {
		return cabinOrigin(slotIndex).offset(-3, 1, 2);
	}

	public static BlockPos helmPos(int slotIndex) {
		return cabinOrigin(slotIndex).offset(0, 1, 7);
	}

	public static BlockPos playerSpawnPos(int slotIndex) {
		return cabinOrigin(slotIndex).offset(0, 1, 3);
	}

	public static BlockPos crewSpawnPos(int slotIndex, int crewIndex) {
		BlockPos base = cabinOrigin(slotIndex);
		return switch (Math.floorMod(crewIndex, 4)) {
			case 0 -> base.offset(0, 1, 3);
			case 1 -> base.offset(-1, 1, 2);
			case 2 -> base.offset(1, 1, 2);
			default -> base.offset(0, 1, 1);
		};
	}

	public static void buildCabin(
		ServerLevel transitLevel,
		int slotIndex,
		CompoundTag cargoTag,
		HolderLookup.Provider registries
	) {
		BlockPos origin = cabinOrigin(slotIndex);
		transitLevel.getChunk(origin.getX() >> 4, origin.getZ() >> 4);
		transitLevel.getChunk((origin.getX() + 16) >> 4, origin.getZ() >> 4);
		transitLevel.getChunk((origin.getX() - 16) >> 4, origin.getZ() >> 4);

		BlockState hull = ModBlocks.STARSHIP_HULL_PLATING.defaultBlockState();
		BlockState hullSlab = ModBlocks.STARSHIP_HULL_SLAB.defaultBlockState();
		BlockState hullSlabTop = hullSlab.setValue(SlabBlock.TYPE, SlabType.TOP);
		BlockState stairsEast = ModBlocks.STARSHIP_HULL_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
		BlockState stairsWest = ModBlocks.STARSHIP_HULL_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
		BlockState ribbed = ModBlocks.STARSHIP_RIBBED_PANEL.defaultBlockState();
		BlockState grate = ModBlocks.STARSHIP_GRATE.defaultBlockState();
		BlockState glass = ModBlocks.REINFORCED_VIEWPORT_GLASS.defaultBlockState();
		BlockState light = ModBlocks.STARSHIP_LIGHT_STRIP.defaultBlockState();
		BlockState thruster = ModBlocks.STARSHIP_THRUSTER_BLOCK.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();

		for (int dz = -10; dz <= 10; dz++) {
			int halfW = dz >= 8 ? 3 : (dz >= 6 ? 4 : 5);
			int roofH = dz >= 8 ? 5 : 6;
			for (int dx = -6; dx <= 6; dx++) {
				for (int dy = -1; dy <= 7; dy++) {
					BlockPos p = origin.offset(dx, dy, dz);
					if (Math.abs(dx) > halfW || dy < 0 || dy > roofH) {
						transitLevel.setBlock(p, air, Block.UPDATE_CLIENTS);
						continue;
					}

					boolean isFloor = (dy == 0);
					boolean isRoof = (dy == roofH);
					boolean isSideWall = (Math.abs(dx) == halfW);
					boolean isFrontNose = (dz == 10);
					boolean isRearStern = (dz == -10);

					if (isFloor) {
						boolean centerWalk = Math.abs(dx) <= 1 && Math.abs(dz) <= 8;
						boolean strip = Math.abs(dx) == 2 && (dz % 3 == 0);
						transitLevel.setBlock(p, strip ? light : (centerWalk ? grate : hull), Block.UPDATE_CLIENTS);
					} else if (isRoof) {
						boolean skylight = Math.abs(dx) <= halfW - 2 && dz >= -8 && dz <= 8;
						if (skylight) {
							transitLevel.setBlock(p, glass, Block.UPDATE_CLIENTS);
						} else if (Math.abs(dx) == halfW) {
							// Sleek aerodynamic beveled hull shoulders along roof flanks!
							transitLevel.setBlock(p, dx < 0 ? stairsEast : stairsWest, Block.UPDATE_CLIENTS);
						} else {
							transitLevel.setBlock(p, hull, Block.UPDATE_CLIENTS);
						}
					} else if (isFrontNose) {
						boolean frame = (dy == 1 && Math.abs(dx) == halfW) || (Math.abs(dx) == halfW && dy >= roofH - 1);
						transitLevel.setBlock(p, frame ? ribbed : glass, Block.UPDATE_CLIENTS);
					} else if (isRearStern) {
						boolean window = Math.abs(dx) <= 3 && dy >= 1 && dy <= 5;
						boolean nacelle = Math.abs(dx) >= 4 && dy >= 1 && dy <= 2;
						transitLevel.setBlock(p, window ? glass : (nacelle ? thruster : ribbed), Block.UPDATE_CLIENTS);
					} else if (isSideWall) {
						boolean rib = (dz % 4 == 0) || dy == 1 || dy == roofH - 1;
						transitLevel.setBlock(p, rib ? ribbed : glass, Block.UPDATE_CLIENTS);
					} else {
						transitLevel.setBlock(p, air, Block.UPDATE_CLIENTS);
					}
				}
			}
		}

		// Sleek exterior swept delta wings beveled with Starship Hull Slabs!
		for (int side : new int[]{-1, 1}) {
			for (int dz = -9; dz <= -2; dz++) {
				int wingSpan = 1 + Math.max(0, (-2 - dz) / 2);
				for (int w = 1; w <= wingSpan; w++) {
					BlockState wingBlock = (w == wingSpan) ? hullSlab : hull;
					transitLevel.setBlock(origin.offset(side * (5 + w), 1, dz), wingBlock, Block.UPDATE_CLIENTS);
				}
			}
		}

		// Forward Bridge Consoles (all cleanly oriented facing NORTH toward the seated captain!)
		BlockPos helm = helmPos(slotIndex);
		transitLevel.setBlock(
			helm,
			ModBlocks.STARSHIP_HELM.defaultBlockState().setValue(StarshipHelmBlock.FACING, Direction.NORTH),
			Block.UPDATE_ALL
		);
		transitLevel.setBlock(
			helm.offset(-1, 0, 0),
			ModBlocks.SOLAR_TELEMETRY_MONITOR.defaultBlockState().setValue(SolarTelemetryMonitorBlock.FACING, Direction.NORTH),
			Block.UPDATE_ALL
		);
		transitLevel.setBlock(
			helm.offset(1, 0, 0),
			ModBlocks.STELLAR_CONTROL_CONSOLE.defaultBlockState().setValue(StellarControlConsoleBlock.FACING, Direction.NORTH),
			Block.UPDATE_ALL
		);

		// Synced 27-Slot Pressurized Cargo Locker facing EAST into the main deck walkway
		BlockPos lockerPos = cargoLockerPos(slotIndex);
		transitLevel.setBlock(
			lockerPos,
			ModBlocks.STARSHIP_CARGO_LOCKER.defaultBlockState().setValue(StarshipCargoLockerBlock.FACING, Direction.EAST),
			Block.UPDATE_ALL
		);
		BlockEntity be = transitLevel.getBlockEntity(lockerPos);
		if (be instanceof StarshipCargoLockerBlockEntity locker) {
			locker.importCargoTag(cargoTag, registries);
		}

		// Installed Spacecraft Utility Bay (strictly matching modules fabricated in the Starship Workbench!)
		transitLevel.setBlock(origin.offset(3, 1, 0), ModBlocks.SUIT_CHARGER.defaultBlockState(), Block.UPDATE_ALL);
		transitLevel.setBlock(origin.offset(3, 1, 2), ModBlocks.STARSHIP_RIBBED_PANEL.defaultBlockState(), Block.UPDATE_ALL);
		transitLevel.setBlock(origin.offset(3, 2, 2), ModBlocks.STARSHIP_LIGHT_STRIP.defaultBlockState(), Block.UPDATE_ALL);
		transitLevel.setBlock(origin.offset(-3, 1, 0), ModBlocks.STARSHIP_RIBBED_PANEL.defaultBlockState(), Block.UPDATE_ALL);

		// Aft Crew Cryo-Berths & Aft Thruster Telemetry Conduits (dz = -7..-4)
		for (int side : new int[]{-1, 1}) {
			int bx = side * 3;
			for (int dz = -7; dz <= -5; dz++) {
				transitLevel.setBlock(origin.offset(bx, 1, dz), hullSlab, Block.UPDATE_CLIENTS);
				transitLevel.setBlock(origin.offset(bx, 3, dz), hullSlabTop, Block.UPDATE_CLIENTS);
			}
			transitLevel.setBlock(origin.offset(bx, 1, -8), ModBlocks.STARSHIP_THRUSTER_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
			transitLevel.setBlock(origin.offset(bx, 2, -8), ModBlocks.STARSHIP_LIGHT_STRIP.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		// Overhead ceiling light beams along central walkway
		transitLevel.setBlock(origin.offset(-2, 5, -3), hullSlabTop.setValue(SlabBlock.TYPE, SlabType.TOP), Block.UPDATE_CLIENTS);
		transitLevel.setBlock(origin.offset(2, 5, -3), hullSlabTop.setValue(SlabBlock.TYPE, SlabType.TOP), Block.UPDATE_CLIENTS);
		BlockState invStairE = stairsEast.setValue(StairBlock.HALF, Half.TOP);
		BlockState invStairW = stairsWest.setValue(StairBlock.HALF, Half.TOP);
		transitLevel.setBlock(origin.offset(-3, 5, 3), invStairE, Block.UPDATE_CLIENTS);
		transitLevel.setBlock(origin.offset(3, 5, 3), invStairW, Block.UPDATE_CLIENTS);

		// Sittable Bridge Command & Co-Pilot Chairs directly behind Forward Consoles
		AABB clearBox = new AABB(origin).inflate(14.0, 10.0, 14.0);
		for (StarshipSeatEntity oldSeat : transitLevel.getEntitiesOfClass(StarshipSeatEntity.class, clearBox)) {
			oldSeat.discard();
		}
		StarshipSeatEntity.spawnAt(transitLevel, origin.getX() + 0.5, origin.getY() + 1.0, origin.getZ() + 5.8, 0.0f);
		StarshipSeatEntity.spawnAt(transitLevel, origin.getX() - 1.2, origin.getY() + 1.0, origin.getZ() + 5.1, 0.0f);
		StarshipSeatEntity.spawnAt(transitLevel, origin.getX() + 2.2, origin.getY() + 1.0, origin.getZ() + 5.1, 0.0f);
	}
}
