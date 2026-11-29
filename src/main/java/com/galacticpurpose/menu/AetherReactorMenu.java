package com.galacticpurpose.menu;

import com.galacticpurpose.reactor.AetherReactorValidator;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModMenus;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.minecraft.core.BlockPos;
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
 * Menu for the 7x7x7 Ultimate Aether Reactor (Slot 0 = Fuel, Slot 1 = Coolant, Slot 2 = Charge Battery/Chestplate).
 */
public class AetherReactorMenu extends AbstractContainerMenu {
	private final Container container;
	private final ContainerData data;
	private final ContainerLevelAccess access;

	public AetherReactorMenu(int syncId, Inventory playerInventory, BlockPos pos) {
		this(
			syncId,
			playerInventory,
			new SimpleContainer(3),
			new SimpleContainerData(10),
			ContainerLevelAccess.create(playerInventory.player.level(), pos)
		);
	}

	public AetherReactorMenu(
		int syncId,
		Inventory playerInventory,
		Container container,
		ContainerData data,
		ContainerLevelAccess access
	) {
		super(ModMenus.AETHER_REACTOR, syncId);
		checkContainerSize(container, 3);
		checkContainerDataCount(data, 10);
		this.container = container;
		this.data = data;
		this.access = access;
		container.startOpen(playerInventory.player);

		// Slot 0: Reactor Fuel
		this.addSlot(new Slot(container, 0, 56, 36) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return AetherReactorValidator.evaluateFuel(stack) != null;
			}
		});
		// Slot 1: Coolant
		this.addSlot(new Slot(container, 1, 56, 62) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return AetherReactorValidator.evaluateCoolant(stack.getItem()) != AetherReactorValidator.CoolantTier.NONE;
			}
		});
		// Slot 2: Charge target (Energy cell or chestplate)
		this.addSlot(new Slot(container, 2, 134, 48) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				EnergyStorage es = EnergyStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack));
				return es != null && es.supportsInsertion();
			}
		});

		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 104 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 162));
		}
		this.addDataSlots(data);
	}

	public long energyStored() {
		return ((long) this.data.get(1) << 15) | (this.data.get(0) & 0x7FFFL);
	}

	public long energyCapacity() {
		long cap = ((long) this.data.get(3) << 15) | (this.data.get(2) & 0x7FFFL);
		return Math.max(1L, cap);
	}

	public int outputPerTick() {
		return (this.data.get(5) << 15) | (this.data.get(4) & 0x7FFF);
	}

	public boolean isMultiblockValid() {
		return this.data.get(6) > 0;
	}

	public int burnRemaining() {
		return this.data.get(7);
	}

	public int burnTotal() {
		return Math.max(1, this.data.get(8));
	}

	public int coolantRemaining() {
		return this.data.get(9);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();

		if (index < 3) {
			if (!this.moveItemStackTo(stack, 3, 39, true)) {
				return ItemStack.EMPTY;
			}
		} else {
			if (AetherReactorValidator.evaluateFuel(stack) != null) {
				if (!this.moveItemStackTo(stack, 0, 1, false)) {
					return ItemStack.EMPTY;
				}
			} else if (AetherReactorValidator.evaluateCoolant(stack.getItem()) != AetherReactorValidator.CoolantTier.NONE) {
				if (!this.moveItemStackTo(stack, 1, 2, false)) {
					return ItemStack.EMPTY;
				}
			} else if (EnergyStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack)) != null) {
				if (!this.moveItemStackTo(stack, 2, 3, false)) {
					return ItemStack.EMPTY;
				}
			} else if (index < 30) {
				if (!this.moveItemStackTo(stack, 30, 39, false)) {
					return ItemStack.EMPTY;
				}
			} else if (!this.moveItemStackTo(stack, 3, 30, false)) {
				return ItemStack.EMPTY;
			}
		}

		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return original;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(this.access, player, ModBlocks.AETHER_REACTOR_CORE);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		this.container.stopOpen(player);
	}
}
