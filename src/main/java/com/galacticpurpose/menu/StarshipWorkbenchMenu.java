package com.galacticpurpose.menu;

import com.galacticpurpose.block.StarshipWorkbenchBlockEntity;
import com.galacticpurpose.item.CreativeEnergyCellItem;
import com.galacticpurpose.item.StarshipFuelCellItem;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import team.reborn.energy.api.base.SimpleEnergyItem;

/**
 * 9x6x9 Multiblock Starship Shipyard Console Menu:
 * - Slots 0..7: 8 spacecraft engineering modules
 * - Slot 8: RF Power Cell intake slot (feeds the 250,000 RF shipyard capacitor)
 * - Button 0: Triggers the 5-second gantry laser-welding sequence to physically assemble a Horizon Lander on the bay pad!
 */
public class StarshipWorkbenchMenu extends AbstractContainerMenu {
	public static final int INPUT_SLOTS = 8;
	public static final int POWER_SLOT_INDEX = 8;
	public static final int BTN_START_FABRICATION = 0;

	public static final int[] REQUIRED_COUNTS = {2, 8, 1, 1, 1, 2, 4, 2};
	public static final int[][] SLOT_COORDS = {
		{58, 18},  // 0: Nose Viewport Glass (2)
		{58, 42},  // 1: Starship Hull Plating (8)
		{28, 42},  // 2: Solar Telemetry Monitor (1) - Port Bridge
		{58, 66},  // 3: Starship Helm (1) - Center Cockpit
		{88, 42},  // 4: Inductive Suit Charger (1) - Starboard Bay
		{28, 66},  // 5: Starship Cargo Locker (2) - Cargo Hold
		{88, 66},  // 6: Starship Thruster Block (4) - Engine Nacelles
		{58, 90}   // 7: Starship Fuel Cell (2) - Propellant Tank
	};

	private final Container container;
	private final ContainerData data;
	private final StarshipWorkbenchBlockEntity blockEntity;

	public StarshipWorkbenchMenu(int syncId, Inventory playerInv, BlockPos pos) {
		this(
			syncId,
			playerInv,
			playerInv.player.level().getBlockEntity(pos) instanceof StarshipWorkbenchBlockEntity be
				? be
				: new SimpleContainer(StarshipWorkbenchBlockEntity.SLOT_COUNT),
			playerInv.player.level().getBlockEntity(pos) instanceof StarshipWorkbenchBlockEntity be
				? be.dataAccess()
				: new SimpleContainerData(6)
		);
	}

	public StarshipWorkbenchMenu(int syncId, Inventory playerInv, Container container, ContainerData data) {
		super(ModMenus.STARSHIP_WORKBENCH, syncId);
		this.container = container;
		this.data = data;
		this.blockEntity = container instanceof StarshipWorkbenchBlockEntity be ? be : null;
		this.addDataSlots(data);

		for (int i = 0; i < INPUT_SLOTS; i++) {
			final int slotIdx = i;
			this.addSlot(new Slot(this.container, i, SLOT_COORDS[i][0], SLOT_COORDS[i][1]) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return matchesSlot(slotIdx, stack);
				}
			});
		}

		// Slot 8: RF Power Cell intake slot
		this.addSlot(new Slot(this.container, POWER_SLOT_INDEX, 174, 22) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return isPowerCell(stack);
			}
		});

		// Player inventory (y=130) & hotbar (y=188)
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				this.addSlot(new Slot(playerInv, col + row * 9 + 9, 26 + col * 18, 130 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			this.addSlot(new Slot(playerInv, col, 26 + col * 18, 188));
		}
	}

	public static boolean isPowerCell(ItemStack stack) {
		return !stack.isEmpty() && (stack.getItem() instanceof SimpleEnergyItem || stack.getItem() instanceof CreativeEnergyCellItem);
	}

	public static Item requiredItem(int slotIdx) {
		return switch (slotIdx) {
			case 0 -> ModBlocks.REINFORCED_VIEWPORT_GLASS.asItem();
			case 1 -> ModBlocks.STARSHIP_HULL_PLATING.asItem();
			case 2 -> ModBlocks.SOLAR_TELEMETRY_MONITOR.asItem();
			case 3 -> ModBlocks.STARSHIP_HELM.asItem();
			case 4 -> ModBlocks.SUIT_CHARGER.asItem();
			case 5 -> ModBlocks.STARSHIP_CARGO_LOCKER.asItem();
			case 6 -> ModBlocks.STARSHIP_THRUSTER_BLOCK.asItem();
			default -> ModItems.REFINED_KEROSENE_CELL;
		};
	}

	public static boolean matchesSlot(int slotIdx, ItemStack stack) {
		if (slotIdx == 7) {
			return stack.getItem() instanceof StarshipFuelCellItem;
		}
		return stack.is(requiredItem(slotIdx));
	}

	public boolean hasAllModules() {
		for (int i = 0; i < INPUT_SLOTS; i++) {
			ItemStack st = this.container.getItem(i);
			if (!matchesSlot(i, st) || st.getCount() < REQUIRED_COUNTS[i]) {
				return false;
			}
		}
		return true;
	}

	public int energyK() {
		return this.data.get(0);
	}

	public int capacityK() {
		return Math.max(1, this.data.get(1));
	}

	public boolean isMultiblockValid() {
		return this.data.get(2) != 0;
	}

	public boolean isFabricating() {
		return this.data.get(3) != 0;
	}

	public int fabTicks() {
		return this.data.get(4);
	}

	public StarshipWorkbenchBlockEntity blockEntity() {
		return this.blockEntity;
	}

	public boolean isBayOccupied() {
		return this.data.get(5) != 0;
	}

	public boolean canStartFabrication(Player player) {
		boolean energyOk = (player != null && player.isCreative())
			|| (energyK() * 1_000L >= StarshipWorkbenchBlockEntity.FABRICATION_RF_COST);
		return isMultiblockValid() && !isFabricating() && !isBayOccupied() && hasAllModules() && energyOk;
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (id == BTN_START_FABRICATION && this.blockEntity != null && player instanceof ServerPlayer sp) {
			return this.blockEntity.tryStartFabrication(sp);
		}
		return false;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack copy = stack.copy();
		int invStart = POWER_SLOT_INDEX + 1;
		int invEnd = invStart + 36;
		if (index <= POWER_SLOT_INDEX) {
			if (!this.moveItemStackTo(stack, invStart, invEnd, true)) {
				return ItemStack.EMPTY;
			}
		} else {
			boolean moved = false;
			if (isPowerCell(stack)) {
				moved = this.moveItemStackTo(stack, POWER_SLOT_INDEX, POWER_SLOT_INDEX + 1, false);
			}
			if (!moved) {
				for (int i = 0; i < INPUT_SLOTS; i++) {
					if (matchesSlot(i, stack)) {
						if (this.moveItemStackTo(stack, i, i + 1, false)) {
							moved = true;
							break;
						}
					}
				}
			}
			if (!moved) {
				return ItemStack.EMPTY;
			}
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return copy;
	}

	@Override
	public boolean stillValid(Player player) {
		return this.container.stillValid(player);
	}
}
