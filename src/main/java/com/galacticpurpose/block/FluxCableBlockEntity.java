package com.galacticpurpose.block;

import com.galacticpurpose.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/**
 * High-throughput TeamReborn Energy conduit block entity: pulls from adjacent generators/batteries,
 * equalizes across connected cables, and pushes evenly into every adjacent energy receiver.
 */
public class FluxCableBlockEntity extends BlockEntity {
	private final long maxTransfer;
	private final SimpleEnergyStorage energyStorage;

	public FluxCableBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.FLUX_CABLE, pos, state);
		this.maxTransfer = state.getBlock() instanceof FluxCableBlock cable
			? cable.maxTransferPerTick()
			: 4_000L;
		this.energyStorage = new SimpleEnergyStorage(this.maxTransfer * 4L, this.maxTransfer, this.maxTransfer) {
			@Override
			protected void onFinalCommit() {
				FluxCableBlockEntity.this.setChanged();
			}
		};
	}

	public EnergyStorage energyStorage() {
		return this.energyStorage;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, FluxCableBlockEntity cable) {
		if (!(level instanceof ServerLevel)) {
			return;
		}

		// 1. Pull energy from adjacent non-cable extractable generators/batteries
		if (cable.energyStorage.amount < cable.energyStorage.capacity) {
			for (Direction dir : Direction.values()) {
				BlockPos neighborPos = pos.relative(dir);
				if (level.getBlockEntity(neighborPos) instanceof FluxCableBlockEntity) {
					continue;
				}
				EnergyStorage source = EnergyStorage.SIDED.find(level, neighborPos, dir.getOpposite());
				if (source != null && source.supportsExtraction() && source.getAmount() > 0L) {
					EnergyStorageUtil.move(source, cable.energyStorage, cable.maxTransfer, null);
					if (cable.energyStorage.amount >= cable.energyStorage.capacity) {
						break;
					}
				}
			}
		}

		if (cable.energyStorage.amount <= 0L) {
			return;
		}

		// 2. Push first to adjacent non-cable machines/consumers
		for (Direction dir : Direction.values()) {
			if (cable.energyStorage.amount <= 0L) {
				break;
			}
			BlockPos neighborPos = pos.relative(dir);
			if (level.getBlockEntity(neighborPos) instanceof FluxCableBlockEntity) {
				continue;
			}
			EnergyStorage target = EnergyStorage.SIDED.find(level, neighborPos, dir.getOpposite());
			if (target != null && target.supportsInsertion()) {
				EnergyStorageUtil.move(cable.energyStorage, target, cable.maxTransfer, null);
			}
		}

		if (cable.energyStorage.amount <= 1L) {
			return;
		}

		// 3. Equalize smoothly into adjacent cables that hold less energy (zero back-and-forth oscillation!)
		for (Direction dir : Direction.values()) {
			if (cable.energyStorage.amount <= 1L) {
				break;
			}
			BlockPos neighborPos = pos.relative(dir);
			if (level.getBlockEntity(neighborPos) instanceof FluxCableBlockEntity other) {
				long diff = cable.energyStorage.amount - other.energyStorage.amount;
				if (diff >= 2L) {
					long share = Math.min(cable.maxTransfer, diff / 2L);
					EnergyStorageUtil.move(cable.energyStorage, other.energyStorage, share, null);
				}
			}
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
		this.energyStorage.amount = Math.max(0L, Math.min(this.energyStorage.capacity, tag.getLong("Energy")));
	}
}
