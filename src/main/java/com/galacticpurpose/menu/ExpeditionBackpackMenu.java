package com.galacticpurpose.menu;

import com.galacticpurpose.item.ExpeditionBackpackItem;
import com.galacticpurpose.registry.ModMenus;
import net.minecraft.core.NonNullList;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Dupe-safe portable container menu for the 3-tier Expedition Backpack (27 / 45 / 54 slots).
 * Prevents backpack nesting and strictly locks the source inventory slot while open.
 */
public class ExpeditionBackpackMenu extends AbstractContainerMenu {
	private final Inventory playerInv;
	private final int lockedInvSlot;
	private final int rows;
	private final int tier;
	private final boolean feedsSuitEnergy;
	private final SimpleContainer backpackContainer;

	public ExpeditionBackpackMenu(int syncId, Inventory playerInv, int lockedInvSlot) {
		super(ModMenus.EXPEDITION_BACKPACK, syncId);
		this.playerInv = playerInv;
		this.lockedInvSlot = lockedInvSlot;

		ItemStack stack = ExpeditionBackpackItem.resolveStackAtSlot(playerInv.player, lockedInvSlot);
		if (stack.getItem() instanceof ExpeditionBackpackItem bp) {
			this.rows = bp.rows();
			this.tier = bp.tier();
			this.feedsSuitEnergy = bp.feedsSuitEnergy();
		} else {
			this.rows = 3;
			this.tier = 1;
			this.feedsSuitEnergy = false;
		}

		int size = this.rows * 9;
		this.backpackContainer = new SimpleContainer(size) {
			@Override
			public void setChanged() {
				super.setChanged();
				ExpeditionBackpackMenu.this.persistToStack();
			}
		};

		if (stack.getItem() instanceof ExpeditionBackpackItem) {
			NonNullList<ItemStack> loaded = ExpeditionBackpackItem.loadContents(stack, size);
			for (int i = 0; i < size; i++) {
				this.backpackContainer.setItem(i, loaded.get(i));
			}
		}

		// Backpack storage grid (y = 18 .. 18 + rows*18)
		for (int row = 0; row < this.rows; row++) {
			for (int col = 0; col < 9; col++) {
				this.addSlot(new Slot(this.backpackContainer, col + row * 9, 8 + col * 18, 18 + row * 18) {
					@Override
					public boolean mayPlace(ItemStack candidate) {
						return !ExpeditionBackpackItem.isDisallowedInside(candidate);
					}
				});
			}
		}

		// Player main inventory (3x9) & hotbar (1x9)
		int playerTopY = 32 + this.rows * 18;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				int invIndex = col + row * 9 + 9;
				addPlayerSlot(playerInv, invIndex, 8 + col * 18, playerTopY + row * 18);
			}
		}
		int hotbarY = playerTopY + 58;
		for (int col = 0; col < 9; col++) {
			addPlayerSlot(playerInv, col, 8 + col * 18, hotbarY);
		}
	}

	private void addPlayerSlot(Inventory inv, int invIndex, int x, int y) {
		if (invIndex == this.lockedInvSlot) {
			this.addSlot(new Slot(inv, invIndex, x, y) {
				@Override
				public boolean mayPickup(Player player) {
					return false;
				}

				@Override
				public boolean mayPlace(ItemStack stack) {
					return false;
				}
			});
		} else {
			this.addSlot(new Slot(inv, invIndex, x, y));
		}
	}

	public int rows() {
		return this.rows;
	}

	public int tier() {
		return this.tier;
	}

	public boolean feedsSuitEnergy() {
		return this.feedsSuitEnergy;
	}

	public int lockedInvSlot() {
		return this.lockedInvSlot;
	}

	public int usedSlots() {
		int count = 0;
		for (int i = 0; i < this.backpackContainer.getContainerSize(); i++) {
			if (!this.backpackContainer.getItem(i).isEmpty()) {
				count++;
			}
		}
		return count;
	}

	public void persistToStack() {
		ItemStack stack = ExpeditionBackpackItem.resolveStackAtSlot(this.playerInv.player, this.lockedInvSlot);
		if (!(stack.getItem() instanceof ExpeditionBackpackItem)) {
			return;
		}
		int size = this.backpackContainer.getContainerSize();
		NonNullList<ItemStack> items = NonNullList.withSize(size, ItemStack.EMPTY);
		for (int i = 0; i < size; i++) {
			items.set(i, this.backpackContainer.getItem(i).copy());
		}
		ExpeditionBackpackItem.saveContents(stack, items);
	}

	@Override
	public void clicked(int slotId, int button, ClickType clickType, Player player) {
		// Prevent swapping the currently opened backpack via hotbar/offhand swap keys!
		if (clickType == ClickType.SWAP) {
			if (button == this.lockedInvSlot || (button == 40 && this.lockedInvSlot == ExpeditionBackpackItem.OFFHAND_SLOT)) {
				return;
			}
		}
		if (slotId >= 0 && slotId < this.slots.size()) {
			Slot s = this.slots.get(slotId);
			if (s.container == this.playerInv && s.getContainerSlot() == this.lockedInvSlot) {
				return;
			}
		}
		super.clicked(slotId, button, clickType, player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		if (slot.container == this.playerInv && slot.getContainerSlot() == this.lockedInvSlot) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		int bagSize = this.rows * 9;
		if (index < bagSize) {
			if (!this.moveItemStackTo(stack, bagSize, this.slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else {
			if (ExpeditionBackpackItem.isDisallowedInside(stack)) {
				return ItemStack.EMPTY;
			}
			if (!this.moveItemStackTo(stack, 0, bagSize, false)) {
				return ItemStack.EMPTY;
			}
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		persistToStack();
		return copy;
	}

	@Override
	public boolean stillValid(Player player) {
		ItemStack stack = ExpeditionBackpackItem.resolveStackAtSlot(player, this.lockedInvSlot);
		return stack.getItem() instanceof ExpeditionBackpackItem bp && bp.rows() == this.rows;
	}

	@Override
	public void removed(Player player) {
		persistToStack();
		super.removed(player);
	}
}
