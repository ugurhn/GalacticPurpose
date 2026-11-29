package com.galacticpurpose.block;

import com.galacticpurpose.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;

/**
 * Port block entity resolving its enclosing Aether Reactor Core at axial offset 3 and auto-pushing 60,000 RF/t.
 */
public class AetherReactorPortBlockEntity extends BlockEntity {
	private final EnergyStorage proxyStorage = new EnergyStorage() {
		@Override
		public boolean supportsInsertion() {
			return false;
		}

		@Override
		public long insert(long maxAmount, net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext transaction) {
			return 0L;
		}

		@Override
		public boolean supportsExtraction() {
			AetherReactorCoreBlockEntity core = findLinkedCore();
			return core != null && core.energyStorage().supportsExtraction();
		}

		@Override
		public long extract(long maxAmount, net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext transaction) {
			AetherReactorCoreBlockEntity core = findLinkedCore();
			return core == null ? 0L : core.energyStorage().extract(maxAmount, transaction);
		}

		@Override
		public long getAmount() {
			AetherReactorCoreBlockEntity core = findLinkedCore();
			return core == null ? 0L : core.energyStorage().getAmount();
		}

		@Override
		public long getCapacity() {
			AetherReactorCoreBlockEntity core = findLinkedCore();
			return core == null ? 0L : core.energyStorage().getCapacity();
		}
	};

	public AetherReactorPortBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.AETHER_REACTOR_PORT, pos, state);
	}

	public EnergyStorage energyProxy() {
		return this.proxyStorage;
	}

	public AetherReactorCoreBlockEntity findLinkedCore() {
		if (this.level == null) {
			return null;
		}
		for (Direction dir : Direction.values()) {
			BlockEntity be = this.level.getBlockEntity(this.worldPosition.relative(dir, 3));
			if (be instanceof AetherReactorCoreBlockEntity core) {
				return core;
			}
		}
		return null;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, AetherReactorPortBlockEntity port) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		AetherReactorCoreBlockEntity core = port.findLinkedCore();
		if (core == null || !core.isMultiblockValid() || core.energyStorage().getAmount() <= 0L) {
			return;
		}
		for (Direction dir : Direction.values()) {
			EnergyStorage neighbor = EnergyStorage.SIDED.find(serverLevel, pos.relative(dir), dir.getOpposite());
			if (neighbor != null && neighbor.supportsInsertion()) {
				EnergyStorageUtil.move(
					core.energyStorage(),
					neighbor,
					AetherReactorCoreBlockEntity.MAX_EXTRACT,
					null
				);
				if (core.energyStorage().getAmount() <= 0L) {
					break;
				}
			}
		}
	}
}
