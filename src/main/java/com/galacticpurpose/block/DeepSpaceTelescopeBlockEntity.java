package com.galacticpurpose.block;

import com.galacticpurpose.climate.OverworldHazardTicker;
import com.galacticpurpose.compat.SpaceCompatManager;
import com.galacticpurpose.menu.DeepSpaceTelescopeMenu;
import com.galacticpurpose.progression.MissionProgress;
import com.galacticpurpose.progression.PlayerProgressionState;
import com.galacticpurpose.registry.ModBlockEntities;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/**
 * Interactive Deep Space Telescope BlockEntity with full Star Chart & Spectrometer UI:
 * - Slot 0: RF Battery intake (also accepts Flux Cables via EnergyStorage.SIDED)
 * - Slot 1: Optical Lens / Sensor Catalyst (Amethyst, Spyglass, Bio-Fuel, Quantum Crystal -> 2.5x scan speed)
 * - Slot 2: Output Exoplanet Coordinate Card
 * - Target Sector Selection (Hephaestus-IV / Pelagia-9 / Nyx-0)
 */
public class DeepSpaceTelescopeBlockEntity extends BlockEntity
	implements Container, ExtendedScreenHandlerFactory<BlockPos> {

	public static final long ENERGY_CAPACITY = 100_000L;
	public static final long SCAN_COST_PER_TICK = 40L;
	public static final int SCAN_DURATION_TICKS = 80;

	private final NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
	private final SimpleEnergyStorage energyStorage = new SimpleEnergyStorage(ENERGY_CAPACITY, 50_000L, 0L) {
		@Override
		protected void onFinalCommit() {
			DeepSpaceTelescopeBlockEntity.this.setChanged();
		}
	};

	private boolean scanning = false;
	private int scanTicks = 0;
	private int selectedTargetIndex = 0;
	private ExoplanetRoute readyReward = null;
	private boolean catalystActive = false;

	private final ContainerData dataAccess = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case 0 -> (int) Math.min(30_000, energyStorage.amount / 10L);
				case 1 -> (int) Math.min(30_000, energyStorage.capacity / 10L);
				case 2 -> scanning ? 1 : 0;
				case 3 -> scanTicks;
				case 4 -> selectedTargetIndex;
				case 5 -> computeStatusCode();
				case 6 -> catalystActive ? 1 : 0;
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
		}

		@Override
		public int getCount() {
			return 7;
		}
	};

	public DeepSpaceTelescopeBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.DEEP_SPACE_TELESCOPE, pos, state);
	}

	private int computeStatusCode() {
		if (!(this.level instanceof ServerLevel sl)) return 0;
		if (!SpaceCompatManager.get().isMars(sl)) return 1; // Not on Mars
		if (!OverworldHazardTicker.isExposedToSky(sl, this.worldPosition.above())) return 2; // Blocked sky
		if (this.scanning) return 3; // Scanning
		if (!this.items.get(2).isEmpty() || this.readyReward != null) return 4; // Card ready
		if (this.energyStorage.amount < SCAN_COST_PER_TICK * 10L) return 5; // Low power
		return 0; // Ready
	}

	public static boolean isOpticsCatalyst(ItemStack stack) {
		return stack.is(Items.AMETHYST_SHARD)
			|| stack.is(Items.SPYGLASS)
			|| stack.is(ModItems.EXOTIC_BIO_FUEL)
			|| stack.is(ModItems.QUANTUM_CRYSTAL)
			|| stack.is(ModItems.THERMIUM_CRYSTAL);
	}

	public EnergyStorage energyStorage() {
		return this.energyStorage;
	}

	public boolean isScanning() {
		return this.scanning;
	}

	public int scanTicks() {
		return this.scanTicks;
	}

	public ExoplanetRoute readyReward() {
		return this.readyReward;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, DeepSpaceTelescopeBlockEntity be) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		be.pullBatterySlot();

		if (!be.scanning || be.readyReward != null) {
			return;
		}
		if (!SpaceCompatManager.get().isMars(serverLevel) || !OverworldHazardTicker.isExposedToSky(serverLevel, pos.above())) {
			be.scanning = false;
			be.setChanged();
			return;
		}
		if (be.energyStorage.amount < SCAN_COST_PER_TICK) {
			return;
		}
		be.energyStorage.amount -= SCAN_COST_PER_TICK;
		be.scanTicks += be.catalystActive ? 2 : 1;
		if (be.scanTicks >= SCAN_DURATION_TICKS) {
			be.scanning = false;
			be.scanTicks = 0;
			be.catalystActive = false;
			ExoplanetRoute discovered = pickNextDiscoverableRoute(be.selectedTargetIndex);
			ItemStack card = new ItemStack(ModItems.forCoordinateCard(discovered));
			if (be.items.get(2).isEmpty()) {
				be.items.set(2, card);
			} else {
				be.readyReward = discovered;
			}
			be.selectedTargetIndex = (be.selectedTargetIndex + 1) % 3;
			serverLevel.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.9f, 1.3f);
		}
		be.setChanged();
	}

	private void pullBatterySlot() {
		ItemStack stack = this.items.get(0);
		if (stack.isEmpty() || this.energyStorage.amount >= this.energyStorage.capacity) {
			return;
		}
		ContainerItemContext ctx = ContainerItemContext.ofSingleSlot(InventoryStorage.of(this, null).getSlot(0));
		EnergyStorage itemEnergy = EnergyStorage.ITEM.find(stack, ctx);
		if (itemEnergy != null && itemEnergy.supportsExtraction()) {
			long moved = EnergyStorageUtil.move(itemEnergy, this.energyStorage, 50_000L, null);
			if (moved > 0L) {
				this.setChanged();
			}
		}
	}

	public boolean handleMenuButton(Player player, int buttonId) {
		if (buttonId >= 0 && buttonId <= 2) {
			if (!this.scanning) {
				this.selectedTargetIndex = buttonId;
				this.setChanged();
			}
			return true;
		}
		if (buttonId == 3) {
			return tryStartScan(player);
		}
		return false;
	}

	public boolean tryStartScan(Player player) {
		if (!(this.level instanceof ServerLevel sl)) {
			return false;
		}
		if (!SpaceCompatManager.get().isMars(sl)) {
			if (player != null) {
				player.displayClientMessage(Component.translatable("message.galacticpurpose.telescope_mars_only").withStyle(ChatFormatting.RED), false);
			}
			return false;
		}
		if (!OverworldHazardTicker.isExposedToSky(sl, this.worldPosition.above())) {
			if (player != null) {
				player.displayClientMessage(Component.translatable("message.galacticpurpose.telescope_blocked_sky").withStyle(ChatFormatting.RED), false);
			}
			return false;
		}
		if (this.scanning) {
			return false;
		}
		if (!this.items.get(2).isEmpty()) {
			if (player != null) {
				player.displayClientMessage(Component.translatable("message.galacticpurpose.telescope_output_full").withStyle(ChatFormatting.YELLOW), true);
			}
			return false;
		}
		if (this.energyStorage.amount < SCAN_COST_PER_TICK * 10L) {
			if (player != null) {
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.telescope_no_energy",
						this.energyStorage.amount,
						SCAN_COST_PER_TICK * SCAN_DURATION_TICKS
					).withStyle(ChatFormatting.RED),
					false
				);
			}
			return false;
		}
		ItemStack optics = this.items.get(1);
		this.catalystActive = isOpticsCatalyst(optics);
		if (this.catalystActive && !optics.is(Items.SPYGLASS)) {
			optics.shrink(1);
		}
		this.scanning = true;
		this.scanTicks = 0;
		this.setChanged();
		if (player != null) {
			player.displayClientMessage(Component.translatable("message.galacticpurpose.telescope_started").withStyle(ChatFormatting.YELLOW), true);
		}
		return true;
	}

	/**
	 * Direct interact helper preserved for headless automation & GameTest compatibility.
	 */
	public void handleInteract(Player player) {
		if (!this.items.get(2).isEmpty()) {
			ItemStack card = this.items.get(2).copy();
			this.items.set(2, ItemStack.EMPTY);
			player.getInventory().placeItemBackInInventory(card);
			if (player instanceof ServerPlayer sp) {
				PlayerProgressionState.grant(sp, MissionProgress.BIT_TELESCOPE_SCANNED);
			}
			this.setChanged();
			return;
		}
		if (this.readyReward != null) {
			ItemStack card = new ItemStack(ModItems.forCoordinateCard(this.readyReward));
			player.getInventory().placeItemBackInInventory(card);
			if (player instanceof ServerPlayer sp) {
				PlayerProgressionState.grant(sp, MissionProgress.BIT_TELESCOPE_SCANNED);
			}
			player.displayClientMessage(
				Component.translatable(
					"message.galacticpurpose.telescope_discovered",
					Component.translatable(this.readyReward.translationKey())
				).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
				false
			);
			this.readyReward = null;
			this.setChanged();
			return;
		}
		if (this.scanning) {
			int pct = Math.min(100, Math.round((this.scanTicks / (float) SCAN_DURATION_TICKS) * 100.0f));
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.telescope_progress", pct, this.energyStorage.amount)
					.withStyle(ChatFormatting.AQUA),
				true
			);
			return;
		}
		tryStartScan(player);
	}

	public static ExoplanetRoute pickNextDiscoverableRoute(int index) {
		return switch (Math.floorMod(index, 3)) {
			case 0 -> ExoplanetRoute.HEPHAESTUS_IV;
			case 1 -> ExoplanetRoute.PELAGIA_9;
			default -> ExoplanetRoute.NYX_0;
		};
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putLong("Energy", this.energyStorage.amount);
		tag.putBoolean("Scanning", this.scanning);
		tag.putInt("ScanTicks", this.scanTicks);
		tag.putInt("NextRoute", this.selectedTargetIndex);
		tag.putBoolean("CatalystActive", this.catalystActive);
		if (this.readyReward != null) {
			tag.putInt("ReadyReward", this.readyReward.ordinal());
		}
		ContainerHelper.saveAllItems(tag, this.items, registries);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		this.energyStorage.amount = Math.max(0L, Math.min(ENERGY_CAPACITY, tag.getLong("Energy")));
		this.scanning = tag.getBoolean("Scanning");
		this.scanTicks = Math.max(0, tag.getInt("ScanTicks"));
		this.selectedTargetIndex = Math.floorMod(tag.getInt("NextRoute"), 3);
		this.catalystActive = tag.getBoolean("CatalystActive");
		this.readyReward = tag.contains("ReadyReward") ? ExoplanetRoute.byOrdinal(tag.getInt("ReadyReward")) : null;
		this.items.clear();
		ContainerHelper.loadAllItems(tag, this.items, registries);
	}

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return this.worldPosition;
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("block.galacticpurpose.deep_space_telescope");
	}

	@Override
	public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
		return new DeepSpaceTelescopeMenu(
			syncId, playerInventory, this, this.dataAccess, ContainerLevelAccess.create(this.level, this.worldPosition)
		);
	}

	@Override
	public int getContainerSize() {
		return this.items.size();
	}

	@Override
	public boolean isEmpty() {
		for (ItemStack s : this.items) {
			if (!s.isEmpty()) return false;
		}
		return true;
	}

	@Override
	public ItemStack getItem(int slot) {
		return this.items.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack removed = ContainerHelper.removeItem(this.items, slot, amount);
		if (!removed.isEmpty()) this.setChanged();
		return removed;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return ContainerHelper.takeItem(this.items, slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		this.items.set(slot, stack);
		if (stack.getCount() > this.getMaxStackSize()) {
			stack.setCount(this.getMaxStackSize());
		}
		this.setChanged();
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void clearContent() {
		this.items.clear();
		this.setChanged();
	}
}
