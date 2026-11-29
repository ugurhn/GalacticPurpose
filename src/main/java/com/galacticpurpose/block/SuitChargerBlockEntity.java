package com.galacticpurpose.block;

import com.galacticpurpose.item.SuitEnergyHelper;
import com.galacticpurpose.registry.ModBlockEntities;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;
import team.reborn.energy.api.base.SimpleEnergyStorage;

import java.util.List;

/**
 * Block entity storing up to 500,000 RF and wirelessly transferring charge into
 * equipped suit chestplates and carried batteries for players standing on top.
 */
public class SuitChargerBlockEntity extends BlockEntity {
	public static final long CAPACITY = SuitEnergyHelper.SUIT_CAPACITY;
	public static final long MAX_RECEIVE = 8_000L;
	public static final long CHARGE_RATE_PER_TICK = 4_000L;

	private final SimpleEnergyStorage energyStorage = new SimpleEnergyStorage(CAPACITY, MAX_RECEIVE, CHARGE_RATE_PER_TICK) {
		@Override
		protected void onFinalCommit() {
			SuitChargerBlockEntity.this.setChanged();
		}
	};

	public SuitChargerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.SUIT_CHARGER, pos, state);
	}

	public EnergyStorage energyStorage() {
		return this.energyStorage;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, SuitChargerBlockEntity charger) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		boolean transferred = false;
		if (charger.energyStorage.amount > 0L) {
			AABB padBox = new AABB(pos).inflate(0.35, 1.35, 0.35);
			List<ServerPlayer> players = serverLevel.getEntitiesOfClass(ServerPlayer.class, padBox);
			for (ServerPlayer player : players) {
				if (charger.energyStorage.amount <= 0L) {
					break;
				}
				if (charger.chargePlayerEquipment(player)) {
					transferred = true;
				}
			}
		}

		boolean shouldLit = transferred || charger.energyStorage.amount > 0L;
		if (state.getValue(SuitChargerBlock.LIT) != shouldLit) {
			serverLevel.setBlock(pos, state.setValue(SuitChargerBlock.LIT, shouldLit), Block.UPDATE_CLIENTS);
		}
		if (transferred && serverLevel.getGameTime() % 4L == 0L) {
			serverLevel.sendParticles(
				ParticleTypes.ELECTRIC_SPARK,
				pos.getX() + 0.5,
				pos.getY() + 1.05,
				pos.getZ() + 0.5,
				3,
				0.28,
				0.22,
				0.28,
				0.02
			);
		}
	}

	private boolean chargePlayerEquipment(ServerPlayer player) {
		boolean anyMoved = false;
		Inventory inv = player.getInventory();
		InventoryStorage invStorage = InventoryStorage.of(inv, null);
		int size = inv.getContainerSize();

		// Prioritize equipped armor & offhand slots (indexes >= inv.items.size()) before backpack cells
		for (int i = inv.items.size(); i < size && this.energyStorage.amount > 0L; i++) {
			if (chargeSlot(inv, invStorage, i)) {
				anyMoved = true;
			}
		}
		for (int i = 0; i < inv.items.size() && this.energyStorage.amount > 0L; i++) {
			if (chargeSlot(inv, invStorage, i)) {
				anyMoved = true;
			}
		}
		return anyMoved;
	}

	private boolean chargeSlot(Inventory inv, InventoryStorage invStorage, int slotIndex) {
		ItemStack stack = inv.getItem(slotIndex);
		if (stack.isEmpty() || this.energyStorage.amount <= 0L) {
			return false;
		}
		EnergyStorage itemEnergy = EnergyStorage.ITEM.find(
			stack,
			ContainerItemContext.ofSingleSlot(invStorage.getSlot(slotIndex))
		);
		if (itemEnergy == null || !itemEnergy.supportsInsertion() || itemEnergy.getAmount() >= itemEnergy.getCapacity()) {
			return false;
		}
		long moved = EnergyStorageUtil.move(this.energyStorage, itemEnergy, CHARGE_RATE_PER_TICK, null);
		if (moved > 0L) {
			this.setChanged();
			return true;
		}
		return false;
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
