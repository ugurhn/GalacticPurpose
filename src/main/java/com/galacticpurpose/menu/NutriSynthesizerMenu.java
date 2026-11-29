package com.galacticpurpose.menu;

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
 * Container menu for the Nutri-Synthesizer (Slot 0 = Battery, Slots 1-2 = Ingredients, Slot 3 = Output).
 */
public class NutriSynthesizerMenu extends AbstractContainerMenu {
	private final Container container;
	private final ContainerData data;
	private final ContainerLevelAccess access;

	public NutriSynthesizerMenu(int syncId, Inventory playerInventory, BlockPos pos) {
		this(
			syncId,
			playerInventory,
			new SimpleContainer(4),
			new SimpleContainerData(4),
			ContainerLevelAccess.create(playerInventory.player.level(), pos)
		);
	}

	public NutriSynthesizerMenu(
		int syncId,
		Inventory playerInventory,
		Container container,
		ContainerData data,
		ContainerLevelAccess access
	) {
		super(ModMenus.NUTRI_SYNTHESIZER, syncId);
		checkContainerSize(container, 4);
		checkContainerDataCount(data, 4);
		this.container = container;
		this.data = data;
		this.access = access;
		container.startOpen(playerInventory.player);

		// Slot 0: Battery
		this.addSlot(new Slot(container, 0, 12, 46) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return EnergyStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack)) != null;
			}
		});
		// Slot 1 & 2: Two ingredient inputs
		this.addSlot(new Slot(container, 1, 52, 34));
		this.addSlot(new Slot(container, 2, 52, 58));
		// Slot 3: Culinary Output
		this.addSlot(new Slot(container, 3, 134, 46) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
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

	public int energyStored() {
		return this.data.get(0) * 10;
	}

	public int energyCapacity() {
		return Math.max(10, this.data.get(1) * 10);
	}

	public int progress() {
		return this.data.get(2);
	}

	public int maxProgress() {
		return Math.max(1, this.data.get(3));
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();

		if (index < 4) {
			if (!this.moveItemStackTo(stack, 4, 40, true)) {
				return ItemStack.EMPTY;
			}
		} else {
			if (EnergyStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack)) != null) {
				if (!this.moveItemStackTo(stack, 0, 1, false)) {
					return ItemStack.EMPTY;
				}
			} else if (!this.moveItemStackTo(stack, 1, 3, false)) {
				if (index < 31) {
					if (!this.moveItemStackTo(stack, 31, 40, false)) {
						return ItemStack.EMPTY;
					}
				} else if (!this.moveItemStackTo(stack, 4, 31, false)) {
					return ItemStack.EMPTY;
				}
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
		return stillValid(this.access, player, ModBlocks.NUTRI_SYNTHESIZER);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		this.container.stopOpen(player);
	}
}
