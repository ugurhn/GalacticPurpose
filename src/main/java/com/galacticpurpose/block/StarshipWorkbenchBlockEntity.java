package com.galacticpurpose.block;

import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.item.CreativeEnergyCellItem;
import com.galacticpurpose.item.StarshipFuelCellItem;
import com.galacticpurpose.menu.StarshipWorkbenchMenu;
import com.galacticpurpose.power.PowerMultiblockValidator;
import com.galacticpurpose.progression.MissionProgress;
import com.galacticpurpose.progression.PlayerProgressionState;
import com.galacticpurpose.registry.ModBlockEntities;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;
import team.reborn.energy.api.base.SimpleEnergyItem;
import team.reborn.energy.api.base.SimpleEnergyStorage;

import java.util.List;

/**
 * Controller BlockEntity for the 9x6x9 Multiblock Starship Shipyard (Drydock Gantry):
 * - Stores 8 spacecraft modules + Slot 8 RF Power Cell intake + 250,000 RF capacitor
 * - Executes a 5-second (100-tick) gantry laser-welding sequence to physically fabricate a Horizon Lander on the bay pad
 * - Automatically repairs hull integrity & recharges RF of any Horizon Lander parked on its drydock pad!
 */
public class StarshipWorkbenchBlockEntity extends BlockEntity
	implements Container, ExtendedScreenHandlerFactory<BlockPos> {

	public static final int SLOT_COUNT = 9; // 0..7 ship modules, 8 = Power Cell intake
	public static final int POWER_SLOT = 8;
	public static final long CAPACITY = 250_000L;
	public static final long MAX_INSERT = 10_000L;
	public static final long FABRICATION_RF_COST = 100_000L;
	public static final int FABRICATION_TICKS = 100;

	private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
	private final SimpleEnergyStorage energyStorage = new SimpleEnergyStorage(CAPACITY, MAX_INSERT, 0L) {
		@Override
		protected void onFinalCommit() {
			StarshipWorkbenchBlockEntity.this.setChanged();
		}
	};

	private boolean multiblockValid = false;
	private boolean bayOccupied = false;
	private boolean fabricating = false;
	private int fabTicks = 0;
	private int pendingFuel = 1000;
	private int tickCounter = 0;

	private final ContainerData dataAccess = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case 0 -> (int) Math.min(30_000L, energyStorage.amount / 1_000L);
				case 1 -> (int) (CAPACITY / 1_000L);
				case 2 -> multiblockValid ? 1 : 0;
				case 3 -> fabricating ? 1 : 0;
				case 4 -> fabTicks;
				case 5 -> bayOccupied ? 1 : 0;
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
		}

		@Override
		public int getCount() {
			return 6;
		}
	};

	public StarshipWorkbenchBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.STARSHIP_WORKBENCH, pos, state);
	}

	public EnergyStorage energyStorage() {
		return this.energyStorage;
	}

	public ContainerData dataAccess() {
		return this.dataAccess;
	}

	public long storedEnergy() {
		return this.energyStorage.amount;
	}

	public void addEnergyForTesting(long amount) {
		this.energyStorage.amount = Math.min(CAPACITY, Math.max(0L, this.energyStorage.amount + amount));
		this.setChanged();
	}

	public boolean isMultiblockValid() {
		return this.multiblockValid;
	}

	public boolean isFabricating() {
		return this.fabricating;
	}

	public int fabTicks() {
		return this.fabTicks;
	}

	public Direction consoleFacing() {
		BlockState st = getBlockState();
		return st.hasProperty(StarshipWorkbenchBlock.FACING)
			? st.getValue(StarshipWorkbenchBlock.FACING)
			: Direction.NORTH;
	}

	public BlockPos padCenterPos() {
		return PowerMultiblockValidator.shipyardPadCenter(this.worldPosition, consoleFacing());
	}

	public boolean hasAllModules() {
		for (int i = 0; i < StarshipWorkbenchMenu.INPUT_SLOTS; i++) {
			ItemStack st = this.items.get(i);
			if (!StarshipWorkbenchMenu.matchesSlot(i, st) || st.getCount() < StarshipWorkbenchMenu.REQUIRED_COUNTS[i]) {
				return false;
			}
		}
		return true;
	}

	public boolean checkAndRefreshStatus(ServerLevel level) {
		this.multiblockValid = PowerMultiblockValidator.validateShipyard(level, this.worldPosition, consoleFacing()).valid();
		this.bayOccupied = !findShipsOnPad(level).isEmpty();
		return this.multiblockValid;
	}

	private List<InterstellarShipEntity> findShipsOnPad(ServerLevel level) {
		BlockPos center = padCenterPos();
		AABB bayBox = new AABB(center.above()).inflate(4.5, 4.0, 4.5);
		return level.getEntitiesOfClass(InterstellarShipEntity.class, bayBox, InterstellarShipEntity::isAlive);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, StarshipWorkbenchBlockEntity be) {
		if (!(level instanceof ServerLevel sl)) {
			return;
		}
		// 1. Drain RF from Power Cell intake slot (Slot 8)
		ItemStack cell = be.items.get(POWER_SLOT);
		if (!cell.isEmpty() && be.energyStorage.amount < CAPACITY) {
			if (cell.getItem() instanceof CreativeEnergyCellItem) {
				be.energyStorage.amount = CAPACITY;
				be.setChanged();
			} else if (cell.getItem() instanceof SimpleEnergyItem sei) {
				long avail = sei.getStoredEnergy(cell);
				long move = Math.min(avail, Math.min(MAX_INSERT, CAPACITY - be.energyStorage.amount));
				if (move > 0L) {
					sei.setStoredEnergy(cell, avail - move);
					be.energyStorage.amount += move;
					be.setChanged();
				}
			} else {
				ContainerItemContext ctx = ContainerItemContext.ofSingleSlot(InventoryStorage.of(be, null).getSlot(POWER_SLOT));
				EnergyStorage itemEnergy = EnergyStorage.ITEM.find(cell, ctx);
				if (itemEnergy != null && itemEnergy.supportsExtraction()) {
					long moved = EnergyStorageUtil.move(itemEnergy, be.energyStorage, MAX_INSERT, null);
					if (moved > 0L) {
						be.setChanged();
					}
				}
			}
		}

		// 2. Refresh multiblock & bay occupancy every 15 ticks
		be.tickCounter++;
		if (be.tickCounter % 15 == 0) {
			be.checkAndRefreshStatus(sl);
		}

		// 3. Animated 5-second Laser Welding Ship Fabrication sequence!
		if (be.fabricating) {
			if (!be.multiblockValid) {
				return; // Pause safely until gantry structure is restored
			}
			be.fabTicks++;
			be.spawnWeldingParticles(sl);
			if (be.fabTicks % 14 == 1) {
				BlockPos center = be.padCenterPos();
				float pitch = 0.85f + 0.55f * (be.fabTicks / (float) FABRICATION_TICKS);
				sl.playSound(null, center, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.7f, pitch);
			}
			if (be.fabTicks >= FABRICATION_TICKS) {
				be.completeFabrication(sl);
			}
			be.setChanged();
			return;
		}

		// 4. Drydock Auto-Service: repair hull & recharge RF for any parked ship sitting on the Shipyard pad!
		if (be.multiblockValid && be.tickCounter % 10 == 0 && be.energyStorage.amount >= 500L) {
			List<InterstellarShipEntity> ships = be.findShipsOnPad(sl);
			for (InterstellarShipEntity ship : ships) {
				if (ship.shipMode() != InterstellarShipEntity.MODE_PARKED) {
					continue;
				}
				boolean serviced = false;
				if (ship.hullIntegrity() < InterstellarShipEntity.MAX_HULL_INTEGRITY && be.energyStorage.amount >= 500L) {
					float repaired = ship.repairHull(2.0f);
					if (repaired > 0.0f) {
						be.energyStorage.amount -= 500L;
						serviced = true;
						sl.sendParticles(
							ParticleTypes.ELECTRIC_SPARK,
							ship.getX(), ship.getY() + 1.8, ship.getZ(),
							8, 2.2, 0.8, 2.2, 0.06
						);
					}
				}
				if (ship.energyStored() < InterstellarShipEntity.MAX_ENERGY && be.energyStorage.amount >= 1_000L) {
					long offer = Math.min(5_000L, be.energyStorage.amount);
					long added = ship.addEnergy(offer);
					if (added > 0L) {
						be.energyStorage.amount -= added;
						serviced = true;
						sl.sendParticles(
							ParticleTypes.END_ROD,
							ship.getX(), ship.getY() + 2.2, ship.getZ(),
							4, 1.8, 0.5, 1.8, 0.03
						);
					}
				}
				if (serviced) {
					be.setChanged();
				}
			}
		}
	}

	private void spawnWeldingParticles(ServerLevel level) {
		BlockPos center = padCenterPos();
		Direction facing = consoleFacing();
		Direction back = facing.getOpposite();
		Direction right = facing.getClockWise();
		double progress = Math.min(1.0, this.fabTicks / (double) FABRICATION_TICKS);
		double targetX = center.getX() + 0.5;
		double targetY = center.getY() + 1.0 + progress * 2.4;
		double targetZ = center.getZ() + 0.5;

		// 3 overhead laser emitter beams converging from gantry rails onto the welding focal point!
		int[][] emitters = {{-4, 5, 4}, {4, 5, 4}, {0, 5, 8}};
		for (int[] e : emitters) {
			double ex = this.worldPosition.getX() + 0.5 + back.getStepX() * e[2] + right.getStepX() * e[0];
			double ey = this.worldPosition.getY() + e[1] + 0.5;
			double ez = this.worldPosition.getZ() + 0.5 + back.getStepZ() * e[2] + right.getStepZ() * e[0];
			for (int s = 1; s <= 5; s++) {
				double t = s / 5.0;
				level.sendParticles(
					ParticleTypes.END_ROD,
					ex + (targetX - ex) * t,
					ey + (targetY - ey) * t,
					ez + (targetZ - ez) * t,
					1, 0.05, 0.05, 0.05, 0.0
				);
			}
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, targetX, targetY, targetZ, 12, 2.4, 0.8, 2.4, 0.12);
	}

	public boolean tryStartFabrication(ServerPlayer player) {
		if (!(this.level instanceof ServerLevel sl)) {
			return false;
		}
		checkAndRefreshStatus(sl);
		if (!this.multiblockValid) {
			if (player != null) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.shipyard_incomplete").withStyle(ChatFormatting.RED),
					false
				);
			}
			return false;
		}
		if (this.fabricating) {
			return false;
		}
		if (this.bayOccupied) {
			if (player != null) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_pad_occupied").withStyle(ChatFormatting.YELLOW),
					false
				);
			}
			return false;
		}
		if (!hasAllModules()) {
			if (player != null) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.shipyard_missing_modules").withStyle(ChatFormatting.GOLD),
					false
				);
			}
			return false;
		}
		boolean creative = player != null && player.isCreative();
		if (!creative && this.energyStorage.amount < FABRICATION_RF_COST) {
			if (player != null) {
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.shipyard_need_rf",
						this.energyStorage.amount / 1_000L,
						FABRICATION_RF_COST / 1_000L
					).withStyle(ChatFormatting.GOLD),
					false
				);
			}
			return false;
		}

		ItemStack fuelStack = this.items.get(7);
		int fuelPerCell = fuelStack.getItem() instanceof StarshipFuelCellItem f ? f.fuelValue() : 250;
		this.pendingFuel = Math.min(InterstellarShipEntity.MAX_FUEL, Math.max(500, fuelPerCell * StarshipWorkbenchMenu.REQUIRED_COUNTS[7]));

		for (int i = 0; i < StarshipWorkbenchMenu.INPUT_SLOTS; i++) {
			this.items.get(i).shrink(StarshipWorkbenchMenu.REQUIRED_COUNTS[i]);
		}
		if (!creative) {
			this.energyStorage.amount = Math.max(0L, this.energyStorage.amount - FABRICATION_RF_COST);
		}
		this.fabricating = true;
		this.fabTicks = 0;
		this.setChanged();

		sl.playSound(null, this.worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.3f, 1.05f);
		if (player != null) {
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.shipyard_fabrication_started").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				false
			);
		}
		return true;
	}

	private void completeFabrication(ServerLevel level) {
		this.fabricating = false;
		this.fabTicks = 0;
		BlockPos padCenter = padCenterPos();
		float yaw = ShipAssemblyPadBlock.resolveLaunchYaw(level, padCenter, consoleFacing());
		InterstellarShipEntity ship = InterstellarShipEntity.spawnParked(
			level,
			padCenter.getX() + 0.5,
			padCenter.getY() + 1.0,
			padCenter.getZ() + 0.5,
			yaw,
			this.pendingFuel,
			InterstellarShipEntity.MAX_ENERGY / 4L,
			false
		);
		this.bayOccupied = true;
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, padCenter.getX() + 0.5, padCenter.getY() + 2.0, padCenter.getZ() + 0.5, 55, 3.0, 1.4, 3.0, 0.16);
		level.sendParticles(ParticleTypes.END_ROD, padCenter.getX() + 0.5, padCenter.getY() + 2.5, padCenter.getZ() + 0.5, 32, 2.5, 1.2, 2.5, 0.08);
		level.playSound(null, padCenter, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.0f, 1.15f);
		PlayerProgressionState.grantServer(level.getServer(), MissionProgress.BIT_SHIP_BUILT);
		Component doneMsg = Component.translatable("message.galacticpurpose.ship_assembled", ship.fuelUnits())
			.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
		for (ServerPlayer sp : level.players()) {
			if (sp.distanceToSqr(padCenter.getX() + 0.5, padCenter.getY() + 1.0, padCenter.getZ() + 0.5) <= 48.0 * 48.0) {
				sp.displayClientMessage(doneMsg, false);
			}
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		ContainerHelper.saveAllItems(tag, this.items, registries);
		tag.putLong("Energy", this.energyStorage.amount);
		tag.putBoolean("Fabricating", this.fabricating);
		tag.putInt("FabTicks", this.fabTicks);
		tag.putInt("PendingFuel", this.pendingFuel);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		this.items.clear();
		ContainerHelper.loadAllItems(tag, this.items, registries);
		this.energyStorage.amount = Math.min(CAPACITY, Math.max(0L, tag.getLong("Energy")));
		this.fabricating = tag.getBoolean("Fabricating");
		this.fabTicks = tag.getInt("FabTicks");
		this.pendingFuel = tag.contains("PendingFuel") ? tag.getInt("PendingFuel") : 1000;
	}

	@Override
	public int getContainerSize() {
		return this.items.size();
	}

	@Override
	public boolean isEmpty() {
		for (ItemStack st : this.items) {
			if (!st.isEmpty()) return false;
		}
		return true;
	}

	@Override
	public ItemStack getItem(int slot) {
		return this.items.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack res = ContainerHelper.removeItem(this.items, slot, amount);
		if (!res.isEmpty()) setChanged();
		return res;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return ContainerHelper.takeItem(this.items, slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		this.items.set(slot, stack);
		setChanged();
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void clearContent() {
		this.items.clear();
		setChanged();
	}

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return this.worldPosition;
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("block.galacticpurpose.starship_workbench");
	}

	@Override
	public AbstractContainerMenu createMenu(int syncId, Inventory inv, Player player) {
		return new StarshipWorkbenchMenu(syncId, inv, this, this.dataAccess);
	}
}
