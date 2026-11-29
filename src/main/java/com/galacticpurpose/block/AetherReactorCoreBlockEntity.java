package com.galacticpurpose.block;

import com.galacticpurpose.menu.AetherReactorMenu;
import com.galacticpurpose.reactor.AetherReactorValidator;
import com.galacticpurpose.registry.ModBlockEntities;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/**
 * Core controller for the 7x7x7 Ultimate MHD Aether Reactor: holds 25,000,000 RF and generates 25,000-35,000 RF/t.
 */
public class AetherReactorCoreBlockEntity extends BlockEntity
	implements Container, ExtendedScreenHandlerFactory<BlockPos> {

	public static final long CAPACITY = 25_000_000L;
	public static final long MAX_EXTRACT = 60_000L;

	// Slots: 0 = Fuel, 1 = Coolant (Ice / Packed Ice / Blue Ice), 2 = Output Charge Battery/Suit
	private final NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
	private final SimpleEnergyStorage energyStorage = new SimpleEnergyStorage(CAPACITY, 0L, MAX_EXTRACT) {
		@Override
		protected void onFinalCommit() {
			AetherReactorCoreBlockEntity.this.setChanged();
		}
	};

	private boolean multiblockValid = false;
	private int validationTicker = 0;
	private int burnTicksRemaining = 0;
	private int burnTicksTotal = 1;
	private long activeBaseRfPerTick = 0L;
	private int coolantTicksRemaining = 0;
	private boolean blueIceBoost = false;
	private long lastOutputPerTick = 0L;
	private float coreTempCelsius = 25.0f;
	private int thermalScramTicks = 0;

	// Client-side BER cache so renderer checks multiblock twice per second instead of every frame
	public boolean clientFrameValid = false;
	public long clientFrameCheckTick = -100L;

	// Exact per-RF split 15-bit integer pairs (< 32,768) for zero-overflow smooth ContainerData networking
	private final ContainerData dataAccess = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case 0 -> (int) (energyStorage.amount & 0x7FFFL);
				case 1 -> (int) (energyStorage.amount >>> 15);
				case 2 -> (int) (energyStorage.capacity & 0x7FFFL);
				case 3 -> (int) (energyStorage.capacity >>> 15);
				case 4 -> (int) (lastOutputPerTick & 0x7FFFL);
				case 5 -> (int) (lastOutputPerTick >>> 15);
				case 6 -> multiblockValid ? 1 : 0;
				case 7 -> burnTicksRemaining;
				case 8 -> Math.max(1, burnTicksTotal);
				case 9 -> coolantTicksRemaining;
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
		}

		@Override
		public int getCount() {
			return 10;
		}
	};

	public AetherReactorCoreBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.AETHER_REACTOR_CORE, pos, state);
	}

	public EnergyStorage energyStorage() {
		return this.energyStorage;
	}

	public boolean isMultiblockValid() {
		return this.multiblockValid;
	}

	public long lastOutputPerTick() {
		return this.lastOutputPerTick;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, AetherReactorCoreBlockEntity core) {
		if (core.validationTicker-- <= 0) {
			core.validationTicker = 20;
			core.multiblockValid = AetherReactorValidator.validate(level, pos).valid();
		}

		long produced = 0L;
		if (core.thermalScramTicks > 0) {
			core.thermalScramTicks--;
			core.coreTempCelsius = Math.max(25.0f, core.coreTempCelsius - 6.5f);
			core.setChanged();
		} else if (core.multiblockValid && core.energyStorage.amount < CAPACITY) {
			if (core.burnTicksRemaining <= 0) {
				core.tryConsumeFuel();
			}
			if (core.burnTicksRemaining > 0) {
				if (core.coolantTicksRemaining <= 0) {
					core.tryConsumeCoolant();
				}
				if (core.coolantTicksRemaining > 0) {
					core.coolantTicksRemaining--;
					core.coreTempCelsius = Math.max(120.0f, core.coreTempCelsius - (core.blueIceBoost ? 4.5f : 2.5f));
					AetherReactorValidator.CoolantTier activeCoolant = core.blueIceBoost
						? AetherReactorValidator.CoolantTier.CRYOGENIC_BLUE
						: AetherReactorValidator.CoolantTier.STANDARD;
					produced = AetherReactorValidator.evaluateActiveOutput(core.activeBaseRfPerTick, activeCoolant);
				} else {
					// Running uncooled builds plasma heat until safety SCRAM activates at 980C!
					core.coreTempCelsius = Math.min(1000.0f, core.coreTempCelsius + 2.4f);
					produced = AetherReactorValidator.evaluateActiveOutput(
						core.activeBaseRfPerTick, AetherReactorValidator.CoolantTier.NONE
					);
					if (core.coreTempCelsius >= 800.0f && level instanceof ServerLevel sl && level.getGameTime() % 5L == 0L) {
						sl.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 1.0, 1.0, 1.0, 0.08);
					}
					if (core.coreTempCelsius >= 980.0f) {
						core.thermalScramTicks = 100;
						produced = 0L;
					}
				}
				core.energyStorage.amount = Math.min(CAPACITY, core.energyStorage.amount + produced);
				if (produced > 0L && level instanceof ServerLevel sl && level.getGameTime() % 40L == 0L) {
					com.galacticpurpose.progression.PlayerProgressionState.grantNearby(
						sl, net.minecraft.world.phys.Vec3.atCenterOf(pos), 48.0,
						com.galacticpurpose.progression.MissionProgress.BIT_AETHER_REACTOR
					);
				}
				core.burnTicksRemaining--;
				core.setChanged();
			} else {
				core.coreTempCelsius = Math.max(25.0f, core.coreTempCelsius - 2.0f);
			}
		} else if (!core.multiblockValid && core.burnTicksRemaining > 0) {
			// Pause reaction cleanly if frame is broken
			core.coreTempCelsius = Math.max(25.0f, core.coreTempCelsius - 2.5f);
			produced = 0L;
		} else {
			core.coreTempCelsius = Math.max(25.0f, core.coreTempCelsius - 2.0f);
		}
		core.lastOutputPerTick = produced;

		core.chargeSlotItem();

		boolean lit = produced > 0L;
		boolean deployed = core.multiblockValid;
		if (state.getValue(AetherReactorCoreBlock.LIT) != lit || state.getValue(AetherReactorCoreBlock.DEPLOYED) != deployed) {
			level.setBlock(
				pos,
				state.setValue(AetherReactorCoreBlock.LIT, lit).setValue(AetherReactorCoreBlock.DEPLOYED, deployed),
				Block.UPDATE_CLIENTS
			);
		}
		if (lit && level instanceof ServerLevel sl && level.getGameTime() % 3L == 0L) {
			sl.sendParticles(
				ParticleTypes.END_ROD,
				pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
				4, 0.75, 0.75, 0.75, 0.03
			);
			sl.sendParticles(
				ParticleTypes.ELECTRIC_SPARK,
				pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
				3, 0.65, 0.65, 0.65, 0.04
			);
		}
	}

	private void tryConsumeFuel() {
		ItemStack fuel = this.items.get(0);
		AetherReactorValidator.FuelSpec spec = AetherReactorValidator.evaluateFuel(fuel);
		if (spec == null) {
			return;
		}
		fuel.shrink(1);
		this.burnTicksRemaining = spec.burnTicks();
		this.burnTicksTotal = spec.burnTicks();
		this.activeBaseRfPerTick = spec.baseRfPerTick();
		this.setChanged();
	}

	private void tryConsumeCoolant() {
		ItemStack coolant = this.items.get(1);
		AetherReactorValidator.CoolantTier tier = AetherReactorValidator.evaluateCoolant(coolant.getItem());
		if (tier == AetherReactorValidator.CoolantTier.NONE) {
			return;
		}
		this.blueIceBoost = (tier == AetherReactorValidator.CoolantTier.CRYOGENIC_BLUE);
		if (coolant.is(Items.WATER_BUCKET)) {
			this.items.set(1, new ItemStack(Items.BUCKET));
		} else {
			coolant.shrink(1);
		}
		this.coolantTicksRemaining = tier.burnTicks();
		this.setChanged();
	}

	private void chargeSlotItem() {
		ItemStack chargeTarget = this.items.get(2);
		if (chargeTarget.isEmpty() || this.energyStorage.amount <= 0L) {
			return;
		}
		ContainerItemContext ctx = ContainerItemContext.ofSingleSlot(InventoryStorage.of(this, null).getSlot(2));
		EnergyStorage itemEnergy = EnergyStorage.ITEM.find(chargeTarget, ctx);
		if (itemEnergy != null && itemEnergy.supportsInsertion() && itemEnergy.getAmount() < itemEnergy.getCapacity()) {
			long chargeRate = Math.min(25_000L, Math.max(1L, this.energyStorage.amount / 2L));
			long moved = EnergyStorageUtil.move(this.energyStorage, itemEnergy, chargeRate, null);
			if (moved > 0L) {
				this.setChanged();
			}
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putLong("Energy", this.energyStorage.amount);
		tag.putInt("BurnTicks", this.burnTicksRemaining);
		tag.putInt("BurnTotal", this.burnTicksTotal);
		tag.putLong("BaseRf", this.activeBaseRfPerTick);
		tag.putInt("CoolantTicks", this.coolantTicksRemaining);
		tag.putBoolean("BlueIceBoost", this.blueIceBoost);
		tag.putFloat("CoreTemp", this.coreTempCelsius);
		tag.putInt("ScramTicks", this.thermalScramTicks);
		ContainerHelper.saveAllItems(tag, this.items, registries);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		this.energyStorage.amount = Math.max(0L, Math.min(CAPACITY, tag.getLong("Energy")));
		this.burnTicksRemaining = Math.max(0, tag.getInt("BurnTicks"));
		this.burnTicksTotal = Math.max(1, tag.getInt("BurnTotal"));
		this.activeBaseRfPerTick = Math.max(0L, tag.getLong("BaseRf"));
		this.coolantTicksRemaining = Math.max(0, tag.getInt("CoolantTicks"));
		this.blueIceBoost = tag.getBoolean("BlueIceBoost");
		this.coreTempCelsius = tag.contains("CoreTemp") ? Math.max(25.0f, Math.min(1000.0f, tag.getFloat("CoreTemp"))) : 25.0f;
		this.thermalScramTicks = Math.max(0, tag.getInt("ScramTicks"));
		ContainerHelper.loadAllItems(tag, this.items, registries);
	}

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return this.worldPosition;
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("block.galacticpurpose.aether_reactor_core");
	}

	@Override
	public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
		return new AetherReactorMenu(
			syncId,
			playerInventory,
			this,
			this.dataAccess,
			ContainerLevelAccess.create(this.level, this.worldPosition)
		);
	}

	@Override
	public int getContainerSize() {
		return this.items.size();
	}

	@Override
	public boolean isEmpty() {
		for (ItemStack stack : this.items) {
			if (!stack.isEmpty()) {
				return false;
			}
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
		if (!removed.isEmpty()) {
			this.setChanged();
		}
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
