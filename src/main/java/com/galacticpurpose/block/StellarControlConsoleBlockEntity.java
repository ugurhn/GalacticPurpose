package com.galacticpurpose.block;

import com.galacticpurpose.menu.StellarControlMenu;
import com.galacticpurpose.network.ClientSoundEventPayload;
import com.galacticpurpose.registry.ModBlockEntities;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.ship.OrbitalTransitManager;
import com.galacticpurpose.stellar.StellarEngineeringCalculator;
import com.galacticpurpose.stellar.StellarEngineeringState;
import com.galacticpurpose.stellar.StellarStage;
import com.galacticpurpose.stellar.StellarVantageMode;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;
import team.reborn.energy.api.base.SimpleEnergyStorage;

/**
 * High-capacity (5,000,000 RF) Stellar Engineering bridge console storing Matrix & Wormhole/Protostar modules.
 */
public class StellarControlConsoleBlockEntity extends BlockEntity
	implements Container, ExtendedScreenHandlerFactory<BlockPos> {

	public static final long CAPACITY = StellarEngineeringCalculator.CONSOLE_CAPACITY_RF;
	public static final long MAX_INSERT = StellarEngineeringCalculator.CONSOLE_MAX_INSERT_RF_PER_TICK;

	// 0: Matrix, 1: Destabilizer Coil, 2: Protostar Ignition Seed, 3: Power Cell intake
	private final NonNullList<ItemStack> items = NonNullList.withSize(4, ItemStack.EMPTY);
	private final SimpleEnergyStorage energyStorage = new SimpleEnergyStorage(CAPACITY, MAX_INSERT, 0L) {
		@Override
		protected void onFinalCommit() {
			StellarControlConsoleBlockEntity.this.setChanged();
		}
	};

	private final ContainerData dataAccess = new ContainerData() {
		@Override
		public int get(int index) {
			MinecraftServer server = level != null ? level.getServer() : null;
			StellarEngineeringState stellar = server != null ? StellarEngineeringState.get(server) : null;
			StellarVantageMode localVantage = resolveNearbyVantage();
			boolean inTransit = level != null && level.dimension().equals(OrbitalTransitManager.ORBITAL_TRANSIT_KEY);
			boolean inWarp = inTransit && resolveNearbyVantageWarp();
			boolean nonEarthOrigin = inTransit && resolveNearbyNonEarthOrigin();

			return switch (index) {
				case 0 -> (int) Math.min(30_000, energyStorage.amount / 1_000L);
				case 1 -> (int) Math.min(30_000, energyStorage.capacity / 1_000L);
				case 2 -> stellar != null ? stellar.stage().ordinal() : 0;
				case 3 -> stellar != null ? stellar.selectedSpectrum().ordinal() : 1;
				case 4 -> localVantage.ordinal();
				case 5 -> {
					int flags = 0;
					if (stellar != null) {
						if (stellar.isStage1TargetLocked()) flags |= 1;
						if (stellar.isEventActive()) flags |= 2;
						flags |= ((stellar.eventKind() & 3) << 2);
					}
					if (inTransit) flags |= 16;
					if (inWarp) flags |= 32;
					if (nonEarthOrigin) flags |= 64;
					yield flags;
				}
				case 6 -> stellar != null ? Math.round(stellar.eventProgress() * 100.0f) : 0;
				case 7 -> stellar != null ? Math.round(stellar.earthRestorationProgress() * 100.0f) : 0;
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
		}

		@Override
		public int getCount() {
			return 8;
		}
	};

	public StellarControlConsoleBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.STELLAR_CONTROL_CONSOLE, pos, state);
	}

	public EnergyStorage energyStorage() {
		return this.energyStorage;
	}

	public long storedRf() {
		return this.energyStorage.amount;
	}

	public void addEnergyForTesting(long amount) {
		this.energyStorage.amount = Math.min(CAPACITY, Math.max(0L, this.energyStorage.amount + amount));
		this.setChanged();
	}

	private ServerPlayer resolveNearbyTransitPlayer() {
		if (!(this.level instanceof ServerLevel sl) || !sl.dimension().equals(OrbitalTransitManager.ORBITAL_TRANSIT_KEY)) {
			return null;
		}
		for (ServerPlayer sp : sl.players()) {
			if (sp.distanceToSqr(this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 0.5, this.worldPosition.getZ() + 0.5) <= 24.0 * 24.0) {
				return sp;
			}
		}
		return null;
	}

	private StellarVantageMode resolveNearbyVantage() {
		ServerPlayer sp = resolveNearbyTransitPlayer();
		return sp != null ? OrbitalTransitManager.getPlayerVantageMode(sp) : StellarVantageMode.NONE;
	}

	private boolean resolveNearbyVantageWarp() {
		ServerPlayer sp = resolveNearbyTransitPlayer();
		return sp != null && OrbitalTransitManager.isPlayerInVantageWarp(sp);
	}

	private boolean resolveNearbyNonEarthOrigin() {
		ServerPlayer sp = resolveNearbyTransitPlayer();
		return sp != null && OrbitalTransitManager.isOriginNonEarth(sp);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, StellarControlConsoleBlockEntity be) {
		if (!(level instanceof ServerLevel)) {
			return;
		}
		ItemStack cell = be.items.get(3);
		if (!cell.isEmpty() && be.energyStorage.amount < CAPACITY) {
			ContainerItemContext ctx = ContainerItemContext.ofSingleSlot(InventoryStorage.of(be, null).getSlot(3));
			EnergyStorage itemEnergy = EnergyStorage.ITEM.find(cell, ctx);
			if (itemEnergy != null && itemEnergy.supportsExtraction()) {
				long moved = EnergyStorageUtil.move(itemEnergy, be.energyStorage, MAX_INSERT, null);
				if (moved > 0L) {
					be.setChanged();
				}
			}
		}
	}

	public boolean hasMatrix() {
		return !this.items.get(0).isEmpty() && this.items.get(0).is(ModItems.STELLAR_SINGULARITY_MATRIX);
	}

	public boolean hasDestabilizerCoil() {
		return !this.items.get(1).isEmpty() && this.items.get(1).is(ModItems.SINGULARITY_DESTABILIZER_COIL);
	}

	public boolean hasProtostarSeed() {
		return !this.items.get(2).isEmpty() && this.items.get(2).is(ModItems.PROTOSTAR_IGNITION_SEED);
	}

	public boolean handleConsoleAction(ServerPlayer player, int actionId) {
		if (player == null || player.server == null) {
			return false;
		}
		if (actionId == StellarControlMenu.BTN_GOTO_DEEP_VOID) {
			return OrbitalTransitManager.switchOrLaunchVantage(player, StellarVantageMode.DEEP_VOID_VANTAGE);
		}
		if (actionId == StellarControlMenu.BTN_GOTO_EARTH_ORBIT) {
			return OrbitalTransitManager.switchOrLaunchVantage(player, StellarVantageMode.EARTH_ORBIT_GENESIS);
		}
		if (actionId == StellarControlMenu.BTN_RETURN_FROM_VANTAGE) {
			return OrbitalTransitManager.engageReturnFromVantage(player);
		}
		if (actionId == StellarControlMenu.BTN_RETURN_ORIGIN) {
			return OrbitalTransitManager.engageReturnToOriginBase(player);
		}
		if (OrbitalTransitManager.isPlayerInVantageWarp(player)) {
			return false;
		}
		return handleConsoleAction(player.server, player, OrbitalTransitManager.getPlayerVantageMode(player), actionId);
	}

	public boolean handleConsoleAction(
		MinecraftServer server,
		ServerPlayer player,
		StellarVantageMode vantage,
		int actionId
	) {
		if (server == null) {
			return false;
		}
		StellarEngineeringState stellar = StellarEngineeringState.get(server);
		StellarVantageMode resolvedVantage = vantage != null ? vantage : StellarVantageMode.NONE;

		switch (actionId) {
			case StellarControlMenu.BTN_LOCK_SUN -> {
				var check = StellarEngineeringCalculator.validateStage1Lock(
					stellar.stage(), stellar.isEventActive(), hasMatrix(), hasDestabilizerCoil(), this.energyStorage.amount
				);
				if (check != StellarEngineeringCalculator.ActionCheck.OK) {
					if (player != null) sendRejectMessage(player, check);
					return false;
				}
				stellar.lockStage1Target(server);
				if (player != null) {
					ServerPlayNetworking.send(player, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE, 0.7f, 1.1f));
					player.displayClientMessage(
						Component.translatable("message.galacticpurpose.stellar_target_locked").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
						false
					);
				}
				return true;
			}
			case StellarControlMenu.BTN_DISABLE_STABILIZER -> {
				var check = StellarEngineeringCalculator.validateStage1Destabilize(
					stellar.stage(), stellar.isStage1TargetLocked(), resolvedVantage,
					stellar.isEventActive(), hasMatrix(), hasDestabilizerCoil(), this.energyStorage.amount
				);
				if (check != StellarEngineeringCalculator.ActionCheck.OK) {
					if (player != null) sendRejectMessage(player, check);
					return false;
				}
				this.energyStorage.amount -= StellarEngineeringCalculator.STAGE1_RF_COST;
				this.items.get(1).shrink(1);
				this.setChanged();
				stellar.beginStage1Swallow(server);
				if (player != null) {
					ServerPlayNetworking.send(player, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_WORMHOLE_WARP, 0.85f, 0.70f));
					player.displayClientMessage(
						Component.translatable("message.galacticpurpose.stellar_swallow_started").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
						false
					);
				}
				return true;
			}
			case StellarControlMenu.BTN_CYCLE_SPECTRUM -> {
				if (stellar.stage() != StellarStage.SOLAR_VOIDED_DARKNESS && stellar.stage() != StellarStage.DYING_RED_GIANT && stellar.stage() != StellarStage.VOID_TRANSIT_LOCKED) {
					return false;
				}
				stellar.cycleSpectrum(server);
				return true;
			}
			case StellarControlMenu.BTN_IGNITE_STAR -> {
				var check = StellarEngineeringCalculator.validateStage2Ignite(
					stellar.stage(), resolvedVantage, stellar.isEventActive(), hasMatrix(), hasProtostarSeed(), this.energyStorage.amount
				);
				if (check != StellarEngineeringCalculator.ActionCheck.OK) {
					if (player != null) sendRejectMessage(player, check);
					return false;
				}
				this.energyStorage.amount -= StellarEngineeringCalculator.STAGE2_RF_COST;
				this.items.get(2).shrink(1);
				this.setChanged();
				stellar.beginStage2Genesis(server);
				if (player != null) {
					ServerPlayNetworking.send(player, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_WORMHOLE_WARP, 0.85f, 1.18f));
					player.displayClientMessage(
						Component.translatable(
							"message.galacticpurpose.stellar_genesis_started",
							Component.translatable(stellar.selectedSpectrum().translationKey())
						).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
						false
					);
				}
				return true;
			}
			default -> {
				return false;
			}
		}
	}

	private static void sendRejectMessage(ServerPlayer player, StellarEngineeringCalculator.ActionCheck check) {
		String key = switch (check) {
			case WRONG_VANTAGE -> "message.galacticpurpose.stellar_err_vantage";
			case MISSING_MATRIX -> "message.galacticpurpose.stellar_err_matrix";
			case MISSING_MODULE -> "message.galacticpurpose.stellar_err_module";
			case TARGET_NOT_LOCKED -> "message.galacticpurpose.stellar_err_lock_first";
			case INSUFFICIENT_RF -> "message.galacticpurpose.stellar_err_rf";
			case EVENT_IN_PROGRESS -> "message.galacticpurpose.stellar_err_busy";
			default -> "message.galacticpurpose.stellar_err_stage";
		};
		player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.YELLOW), false);
	}

	public CompoundTag exportStateTag(HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		tag.putLong("Energy", this.energyStorage.amount);
		ContainerHelper.saveAllItems(tag, this.items, registries);
		return tag;
	}

	public void importStateTag(CompoundTag tag, HolderLookup.Provider registries) {
		if (tag == null || tag.isEmpty()) {
			return;
		}
		this.energyStorage.amount = Math.max(0L, Math.min(CAPACITY, tag.getLong("Energy")));
		NonNullList<ItemStack> loaded = NonNullList.withSize(4, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(tag, loaded, registries);
		for (int i = 0; i < 4; i++) {
			this.items.set(i, loaded.get(i));
		}
		this.setChanged();
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		tag.putLong("Energy", this.energyStorage.amount);
		ContainerHelper.saveAllItems(tag, this.items, registries);
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		this.energyStorage.amount = Math.max(0L, Math.min(CAPACITY, tag.getLong("Energy")));
		ContainerHelper.loadAllItems(tag, this.items, registries);
	}

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return this.worldPosition;
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("block.galacticpurpose.stellar_control_console");
	}

	@Override
	public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
		return new StellarControlMenu(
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
		if (stack.getCount() > getMaxStackSize()) stack.setCount(getMaxStackSize());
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
}
