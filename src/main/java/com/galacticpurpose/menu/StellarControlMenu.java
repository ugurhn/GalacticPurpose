package com.galacticpurpose.menu;

import com.galacticpurpose.block.StellarControlConsoleBlockEntity;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.registry.ModMenus;
import com.galacticpurpose.stellar.NewStarSpectrum;
import com.galacticpurpose.stellar.StellarStage;
import com.galacticpurpose.stellar.StellarVantageMode;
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
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Menu handler for the Stellar Engineering Control Console (Matrix, Destabilizer Coil, Protostar Seed, RF Cell).
 */
public class StellarControlMenu extends AbstractContainerMenu {
	public static final int BTN_LOCK_SUN = 0;
	public static final int BTN_DISABLE_STABILIZER = 1;
	public static final int BTN_CYCLE_SPECTRUM = 2;
	public static final int BTN_IGNITE_STAR = 3;
	public static final int BTN_GOTO_DEEP_VOID = 4;
	public static final int BTN_GOTO_EARTH_ORBIT = 5;
	public static final int BTN_RETURN_FROM_VANTAGE = 6;
	public static final int BTN_RETURN_ORIGIN = 7;

	private final Container container;
	private final ContainerData data;
	private final ContainerLevelAccess access;
	private final StellarControlConsoleBlockEntity blockEntity;

	public StellarControlMenu(int syncId, Inventory playerInv, BlockPos pos) {
		this(
			syncId,
			playerInv,
			resolveContainer(playerInv, pos),
			new SimpleContainerData(8),
			ContainerLevelAccess.create(playerInv.player.level(), pos)
		);
	}

	private static Container resolveContainer(Inventory playerInv, BlockPos pos) {
		BlockEntity be = playerInv.player.level().getBlockEntity(pos);
		return be instanceof StellarControlConsoleBlockEntity sbe ? sbe : new SimpleContainer(4);
	}

	public StellarControlMenu(
		int syncId,
		Inventory playerInv,
		Container container,
		ContainerData data,
		ContainerLevelAccess access
	) {
		super(ModMenus.STELLAR_CONTROL, syncId);
		checkContainerSize(container, 4);
		checkContainerDataCount(data, 8);
		this.container = container;
		this.data = data;
		this.access = access;
		this.blockEntity = container instanceof StellarControlConsoleBlockEntity sbe ? sbe : null;
		this.addDataSlots(data);

		// 0: Matrix, 1: Destabilizer Coil, 2: Protostar Seed, 3: Power Cell
		this.addSlot(new Slot(container, 0, 46, 24) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.is(ModItems.STELLAR_SINGULARITY_MATRIX);
			}
		});
		this.addSlot(new Slot(container, 1, 86, 24) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.is(ModItems.SINGULARITY_DESTABILIZER_COIL);
			}
		});
		this.addSlot(new Slot(container, 2, 126, 24) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.is(ModItems.PROTOSTAR_IGNITION_SEED);
			}
		});
		this.addSlot(new Slot(container, 3, 198, 24));

		// Player inventory centered in 252px width (left = 46, top = 142)
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				this.addSlot(new Slot(playerInv, col + row * 9 + 9, 46 + col * 18, 142 + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			this.addSlot(new Slot(playerInv, col, 46 + col * 18, 200));
		}
	}

	@Override
	public boolean clickMenuButton(Player player, int buttonId) {
		if (this.blockEntity != null && player instanceof ServerPlayer sp) {
			return this.blockEntity.handleConsoleAction(sp, buttonId);
		}
		return false;
	}

	public int energyKilo() { return this.data.get(0); }
	public int capacityKilo() { return Math.max(1, this.data.get(1)); }
	public StellarStage stellarStage() { return StellarStage.byOrdinal(this.data.get(2)); }
	public NewStarSpectrum spectrum() { return NewStarSpectrum.byOrdinal(this.data.get(3)); }
	public StellarVantageMode vantageMode() { return StellarVantageMode.byOrdinal(this.data.get(4)); }
	public boolean isStage1Locked() { return (this.data.get(5) & 1) != 0; }
	public boolean isEventActive() { return (this.data.get(5) & 2) != 0; }
	public int eventKind() { return (this.data.get(5) >> 2) & 3; }
	public boolean isInOrbitalTransit() { return (this.data.get(5) & 16) != 0; }
	public boolean isInVantageWarp() { return (this.data.get(5) & 32) != 0; }
	public boolean hasNonEarthOrigin() { return (this.data.get(5) & 64) != 0; }
	public int eventProgressPct() { return this.data.get(6); }
	public int earthRestorationPct() { return this.data.get(7); }

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = this.slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack original = slot.getItem();
		ItemStack copy = original.copy();
		if (index < 4) {
			if (!this.moveItemStackTo(original, 4, this.slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else {
			if (original.is(ModItems.STELLAR_SINGULARITY_MATRIX)) {
				if (!this.moveItemStackTo(original, 0, 1, false)) return ItemStack.EMPTY;
			} else if (original.is(ModItems.SINGULARITY_DESTABILIZER_COIL)) {
				if (!this.moveItemStackTo(original, 1, 2, false)) return ItemStack.EMPTY;
			} else if (original.is(ModItems.PROTOSTAR_IGNITION_SEED)) {
				if (!this.moveItemStackTo(original, 2, 3, false)) return ItemStack.EMPTY;
			} else if (!this.moveItemStackTo(original, 3, 4, false)) {
				return ItemStack.EMPTY;
			}
		}
		if (original.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return copy;
	}

	@Override
	public boolean stillValid(Player player) {
		return stillValid(this.access, player, ModBlocks.STELLAR_CONTROL_CONSOLE);
	}
}
