package com.galacticpurpose.block;

import com.galacticpurpose.climate.OverworldHazardTicker;
import com.galacticpurpose.compat.SpaceCompatManager;
import com.galacticpurpose.power.PowerMultiblockValidator;
import com.galacticpurpose.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/**
 * 5x2x5 Multiblock Solar Concentrator Array core:
 * Generates 650 RF/t on Earth, 480 RF/t on Mars (780 RF/t during Red Giant),
 * pushing high-voltage flux out horizontal/bottom ports (never top skylight).
 */
public class SolarArrayCoreBlockEntity extends BlockEntity {
	public static final long CAPACITY = 2_000_000L;
	public static final long MAX_EXTRACT = 16_000L;
	public static final long EARTH_GENERATION = 650L;
	public static final long MARS_GENERATION = 480L;
	public static final long MARS_RED_GIANT_GENERATION = 780L;

	private final SimpleEnergyStorage energyStorage = new SimpleEnergyStorage(CAPACITY, 0L, MAX_EXTRACT) {
		@Override
		protected void onFinalCommit() {
			SolarArrayCoreBlockEntity.this.setChanged();
		}
	};

	private boolean structureValid = false;
	private long lastOutputPerTick = 0L;

	public SolarArrayCoreBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SOLAR_ARRAY_CORE, pos, state);
	}

	public EnergyStorage energyStorage() {
		return this.energyStorage;
	}

	public boolean isStructureValid() {
		return this.structureValid;
	}

	public long lastOutputPerTick() {
		return this.lastOutputPerTick;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, SolarArrayCoreBlockEntity array) {
		if (!(level instanceof ServerLevel sl)) {
			return;
		}
		if (sl.getGameTime() % 20L == 0L) {
			array.structureValid = PowerMultiblockValidator.validateSolarArray(sl, pos).valid();
		}

		long generated = 0L;
		if (array.structureValid) {
			boolean skyOpen = OverworldHazardTicker.isExposedToSky(sl, pos.above());
			boolean daylight = sl.isDay() && !sl.isRaining();
			var stellarStage = sl.getServer() != null
				? com.galacticpurpose.stellar.StellarEngineeringState.get(sl.getServer()).stage()
				: com.galacticpurpose.stellar.StellarStage.DYING_RED_GIANT;
			if (skyOpen && daylight && stellarStage != com.galacticpurpose.stellar.StellarStage.SOLAR_VOIDED_DARKNESS) {
				if (SpaceCompatManager.get().isMars(sl)) {
					boolean redGiant = com.galacticpurpose.terraforming.MarsTerraformingState.get(sl).isRedGiantActive();
					generated = redGiant ? MARS_RED_GIANT_GENERATION : MARS_GENERATION;
				} else {
					generated = EARTH_GENERATION;
				}
				if (array.energyStorage.amount < CAPACITY) {
					array.energyStorage.amount = Math.min(CAPACITY, array.energyStorage.amount + generated);
					array.setChanged();
				}
			}
		}
		array.lastOutputPerTick = generated;

		boolean lit = generated > 0L;
		if (state.getValue(SolarArrayCoreBlock.LIT) != lit) {
			sl.setBlock(pos, state.setValue(SolarArrayCoreBlock.LIT, lit), Block.UPDATE_CLIENTS);
		}

		// Push power out horizontal & bottom faces (and outer busbar copper faces!)
		if (array.energyStorage.amount > 0L) {
			for (Direction dir : Direction.values()) {
				if (dir == Direction.UP) {
					continue;
				}
				pushToNeighbor(sl, pos.relative(dir), dir.getOpposite(), array.energyStorage);
				if (dir.getAxis().isHorizontal()) {
					// Also export through the adjacent Copper Busbar at ±1 and outer concrete port at ±2!
					pushToNeighbor(sl, pos.relative(dir, 2), dir.getOpposite(), array.energyStorage);
					pushToNeighbor(sl, pos.relative(dir, 3), dir.getOpposite(), array.energyStorage);
				}
				if (array.energyStorage.amount <= 0L) {
					break;
				}
			}
		}
	}

	private static void pushToNeighbor(ServerLevel sl, BlockPos targetPos, Direction fromSide, SimpleEnergyStorage src) {
		if (src.amount <= 0L) {
			return;
		}
		EnergyStorage neighbor = EnergyStorage.SIDED.find(sl, targetPos, fromSide);
		if (neighbor != null && neighbor.supportsInsertion()) {
			EnergyStorageUtil.move(src, neighbor, MAX_EXTRACT, null);
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putLong("Energy", this.energyStorage.amount);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		this.energyStorage.amount = Math.max(0L, Math.min(CAPACITY, tag.getLong("Energy")));
	}
}
