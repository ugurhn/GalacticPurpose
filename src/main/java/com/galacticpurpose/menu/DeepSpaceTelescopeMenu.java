package com.galacticpurpose.menu;

import com.galacticpurpose.block.DeepSpaceTelescopeBlockEntity;
import com.galacticpurpose.progression.MissionProgress;
import com.galacticpurpose.progression.PlayerProgressionState;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModMenus;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import team.reborn.energy.api.EnergyStorage;

/**
 * Container menu for the interactive Deep Space Telescope Star Chart & Spectrometer screen.
 */
public class DeepSpaceTelescopeMenu extends AbstractContainerMenu {
	private final Container container;
	private final ContainerData data;
	private final ContainerLevelAccess access;

	public DeepSpaceTelescopeMenu(int syncId, Inventory playerInv, BlockPos pos) {
		this(syncId, playerInv, new SimpleContainer(3), new SimpleContainerData(7),
			ContainerLevelAccess.create(playerInv.player.level(), pos));
	}

	public DeepSpaceTelescopeMenu(
		int syncId, Inventory playerInv, Container container, ContainerData data, ContainerLevelAccess access
	) {
		super(ModMenus.DEEP_SPACE_TELESCOPE, syncId);
		checkContainerSize(container, 3);
		checkContainerDataCount(data, 7);
		this.container = container;
		this.data = data;
		this.access = access;
		container.startOpen(playerInv.player);

		// Slot 0: Battery / RF cell
		this.addSlot(new Slot(container, 0, 12, 68) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return EnergyStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack)) != null;
			}
		});
		// Slot 1: Optical Lens / Sensor Catalyst
		this.addSlot(new Slot(container, 1, 34, 68) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return DeepSpaceTelescopeBlockEntity.isOpticsCatalyst(stack);
			}
		});
		// Slot 2: Output Coordinate Card
		this.addSlot(new Slot(container, 2, 168, 68) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}

			@Override
			public void onTake(Player player, ItemStack stack) {
				if (player instanceof ServerPlayer sp) {
					PlayerProgressionState.grant(sp, MissionProgress.BIT_TELESCOPE_SCANNED);
				}
				super.onTake(player, stack);
			}
		});

		// Player inventory (y=114) & hotbar (y=172)
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				this.addSlot(new Slot(playerInv, col + row * 9 + 9, 16 + col * 18, 114 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			this.addSlot(new Slot(playerInv, col, 16 + col * 18, 172));
		}
		this.addDataSlots(data);
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		this.access.execute((level, pos) -> {
			if (level.getBlockEntity(pos) instanceof DeepSpaceTelescopeBlockEntity be) {
				be.handleMenuButton(player, id);
			}
		});
		return true;
	}

	public long energyStored() { return this.data.get(0) * 10L; }
	public long energyCapacity() { return Math.max(10L, this.data.get(1) * 10L); }
	public boolean isScanning() { return this.data.get(2) == 1; }
	public int scanTicks() { return this.data.get(3); }
	public int selectedTargetIndex() { return this.data.get(4); }
	public int statusCode() { return this.data.get(5); }
	public boolean isCatalystBoosted() { return this.data.get(6) == 1; }

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) return ItemStack.EMPTY;
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		if (index < 3) {
			if (!this.moveItemStackTo(stack, 3, 39, true)) return ItemStack.EMPTY;
			if (index == 2 && player instanceof ServerPlayer sp) {
				PlayerProgressionState.grant(sp, MissionProgress.BIT_TELESCOPE_SCANNED);
			}
		} else {
			if (EnergyStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack)) != null) {
				if (!this.moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
			} else if (DeepSpaceTelescopeBlockEntity.isOpticsCatalyst(stack)) {
				if (!this.moveItemStackTo(stack, 1, 2, false)) return ItemStack.EMPTY;
			} else if (index < 30) {
				if (!this.moveItemStackTo(stack, 30, 39, false)) return ItemStack.EMPTY;
			} else if (!this.moveItemStackTo(stack, 3, 30, false)) {
				return ItemStack.EMPTY;
			}
		}
		if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
		else slot.setChanged();
		return copy;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(this.access, player, ModBlocks.DEEP_SPACE_TELESCOPE);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		this.container.stopOpen(player);
	}
}
