package com.galacticpurpose.entity;

import com.galacticpurpose.block.StarshipCargoLockerBlockEntity;
import com.galacticpurpose.block.WormholeCoreBlockEntity;
import com.galacticpurpose.exoplanet.ExoplanetGravityCalculator;
import com.galacticpurpose.exoplanet.ExoplanetHazardCalculator;
import com.galacticpurpose.exoplanet.ExoplanetLandmarkBuilder;
import com.galacticpurpose.network.ClientSoundEventPayload;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModEntities;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.ship.StarshipLandingCalculator;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import com.galacticpurpose.wormhole.WormholeState;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Autonomous Wormhole Cargo, Survey & Remote-Outpost Construction Drone for the 7x5x7 Personal Wormhole Relay.
 *
 * <p>Modes:
 * <ul>
 *   <li><b>Empty bay:</b> Planetary Survey Probe — flies through an open Wormhole, scans telemetry, and returns with native samples.</li>
 *   <li><b>Loaded with items:</b> Cargo Relay — delivers all cargo items directly into the destination world's supply locker and returns.</li>
 *   <li><b>Loaded with 16+ Lead Concrete / Hull Plating + Cargo Locker:</b> Remote Outpost Builder — constructs a sealed 5x4x5 emergency bunker on the target planet!</li>
 * </ul>
 */
public class WormholeDroneEntity extends Entity {
	public static final int MODE_IDLE = 0;
	public static final int MODE_APPROACH_CORE = 1;
	public static final int MODE_IN_WORMHOLE = 2;
	public static final int MODE_RETURNING = 3;

	public static final int TRANSIT_DURATION_TICKS = 90;

	private static final EntityDataAccessor<Integer> DATA_MODE =
		SynchedEntityData.defineId(WormholeDroneEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_MISSION_TICKS =
		SynchedEntityData.defineId(WormholeDroneEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_CARGO_COUNT =
		SynchedEntityData.defineId(WormholeDroneEntity.class, EntityDataSerializers.INT);

	private final SimpleContainer cargo = new SimpleContainer(9) {
		@Override
		public void setChanged() {
			super.setChanged();
			WormholeDroneEntity.this.syncCargoCount();
		}
	};

	private BlockPos homePos;
	private BlockPos targetCorePos;
	private ExoplanetRoute missionRoute = ExoplanetRoute.HEPHAESTUS_IV;
	private UUID ownerId;
	private int missionTicks = 0;

	public WormholeDroneEntity(EntityType<? extends WormholeDroneEntity> type, Level level) {
		super(type, level);
		this.noPhysics = false;
		this.setNoGravity(true);
	}

	public static WormholeDroneEntity spawnAt(ServerLevel level, double x, double y, double z, UUID ownerId) {
		WormholeDroneEntity drone = new WormholeDroneEntity(ModEntities.WORMHOLE_DRONE, level);
		drone.setPos(x, y, z);
		drone.homePos = BlockPos.containing(x, y, z);
		drone.ownerId = ownerId;
		level.addFreshEntity(drone);
		return drone;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_MODE, MODE_IDLE);
		builder.define(DATA_MISSION_TICKS, 0);
		builder.define(DATA_CARGO_COUNT, 0);
	}

	public int droneMode() {
		return this.entityData.get(DATA_MODE);
	}

	public int cargoStackCount() {
		return this.entityData.get(DATA_CARGO_COUNT);
	}

	public SimpleContainer cargo() {
		return this.cargo;
	}

	private void syncCargoCount() {
		int count = 0;
		for (int i = 0; i < this.cargo.getContainerSize(); i++) {
			if (!this.cargo.getItem(i).isEmpty()) {
				count++;
			}
		}
		this.entityData.set(DATA_CARGO_COUNT, count);
	}

	@Override
	public boolean isPickable() {
		return droneMode() != MODE_IN_WORMHOLE;
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (this.level().isClientSide) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer sp)) {
			return InteractionResult.CONSUME;
		}
		if (droneMode() != MODE_IDLE) {
			sp.displayClientMessage(
				Component.translatable("message.galacticpurpose.drone_busy").withStyle(ChatFormatting.YELLOW),
				true
			);
			return InteractionResult.CONSUME;
		}
		if (player.isShiftKeyDown()) {
			// Shift+Right-Click opens 9-slot Drone Cargo Bay
			sp.openMenu(new SimpleMenuProvider(
				(syncId, inv, p) -> new DispenserMenu(syncId, inv, this.cargo),
				Component.translatable("container.galacticpurpose.wormhole_drone")
			));
			return InteractionResult.CONSUME;
		}

		// Plain Right-Click: search for an OPEN Wormhole Core within 16 blocks and dispatch!
		ServerLevel sl = (ServerLevel) this.level();
		BlockPos openCore = findNearbyOpenWormholeCore(sl, this.blockPosition(), 16);
		if (openCore != null && tryDispatchToCore(sl, openCore, sp)) {
			return InteractionResult.CONSUME;
		}
		sp.displayClientMessage(
			Component.translatable("message.galacticpurpose.drone_no_open_wormhole").withStyle(ChatFormatting.GOLD),
			false
		);
		return InteractionResult.CONSUME;
	}

	public static BlockPos findNearbyOpenWormholeCore(ServerLevel level, BlockPos center, int radius) {
		BlockPos best = null;
		double bestSq = Double.MAX_VALUE;
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dy = -radius; dy <= radius; dy++) {
				for (int dz = -radius; dz <= radius; dz++) {
					BlockPos p = center.offset(dx, dy, dz);
					if (level.getBlockEntity(p) instanceof WormholeCoreBlockEntity core
						&& core.wormholeState() == WormholeState.OPEN
						&& core.selectedRoute() != null) {
						double dSq = p.distSqr(center);
						if (dSq < bestSq) {
							bestSq = dSq;
							best = p.immutable();
						}
					}
				}
			}
		}
		return best;
	}

	public boolean tryDispatchToCore(ServerLevel level, BlockPos corePos, ServerPlayer commander) {
		if (droneMode() != MODE_IDLE) {
			return false;
		}
		if (!(level.getBlockEntity(corePos) instanceof WormholeCoreBlockEntity core)
			|| core.wormholeState() != WormholeState.OPEN
			|| core.selectedRoute() == null) {
			return false;
		}
		this.homePos = this.blockPosition();
		this.targetCorePos = corePos.immutable();
		this.missionRoute = core.selectedRoute();
		this.ownerId = commander != null ? commander.getUUID() : this.ownerId;
		this.missionTicks = 0;
		this.entityData.set(DATA_MODE, MODE_APPROACH_CORE);
		this.entityData.set(DATA_MISSION_TICKS, 0);
		level.playSound(null, this.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 0.9f, 1.45f);
		if (commander != null) {
			ServerPlayNetworking.send(commander, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE, 0.55f, 1.32f));
			boolean hasCargo = cargoStackCount() > 0;
			commander.displayClientMessage(
				Component.translatable(
					hasCargo ? "message.galacticpurpose.drone_dispatched_cargo" : "message.galacticpurpose.drone_dispatched_survey",
					Component.translatable(this.missionRoute.translationKey())
				).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				false
			);
		}
		return true;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (this.level().isClientSide || droneMode() == MODE_IN_WORMHOLE) {
			return false;
		}
		if (source.getEntity() instanceof Player player && player.isShiftKeyDown() && droneMode() == MODE_IDLE) {
			Containers.dropContents(this.level(), this.blockPosition(), this.cargo);
			if (!player.isCreative()) {
				this.spawnAtLocation(new ItemStack(ModItems.WORMHOLE_CARGO_DRONE));
			}
			this.level().playSound(null, this.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.NEUTRAL, 0.8f, 1.25f);
			this.discard();
			return true;
		}
		return false;
	}

	@Override
	public void tick() {
		super.tick();
		int mode = droneMode();

		if (this.level().isClientSide) {
			if (mode != MODE_IN_WORMHOLE && this.tickCount % 3 == 0) {
				this.level().addParticle(
					ParticleTypes.ELECTRIC_SPARK,
					this.getX(), this.getY() + 0.08, this.getZ(),
					0.0, -0.04, 0.0
				);
			}
			return;
		}

		ServerLevel level = (ServerLevel) this.level();
		if (mode == MODE_IDLE) {
			double bobY = this.homePos != null
				? this.homePos.getY() + 0.35 + Math.sin(this.tickCount * 0.09) * 0.12
				: this.getY();
			this.setPos(this.getX(), Mth.lerp(0.12, this.getY(), bobY), this.getZ());
			this.setYRot(this.getYRot() + 1.4f);
			return;
		}

		if (mode == MODE_APPROACH_CORE) {
			if (this.targetCorePos == null) {
				this.entityData.set(DATA_MODE, MODE_IDLE);
				return;
			}
			Vec3 goal = Vec3.atCenterOf(this.targetCorePos);
			Vec3 diff = goal.subtract(this.position());
			double dist = diff.length();
			if (dist <= 1.25) {
				this.missionTicks = 0;
				this.entityData.set(DATA_MODE, MODE_IN_WORMHOLE);
				this.entityData.set(DATA_MISSION_TICKS, 0);
				level.sendParticles(ParticleTypes.END_ROD, goal.x, goal.y, goal.z, 24, 0.5, 0.5, 0.5, 0.08);
				level.playSound(null, this.targetCorePos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.9f, 1.35f);
				return;
			}
			Vec3 step = diff.normalize().scale(Math.min(dist, 0.32));
			this.setPos(this.getX() + step.x, this.getY() + step.y, this.getZ() + step.z);
			this.setYRot((float) (Math.toDegrees(Math.atan2(-step.x, step.z))));
			if (this.tickCount % 2 == 0) {
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 0.1, this.getZ(), 2, 0.1, 0.05, 0.1, 0.01);
			}
			return;
		}

		if (mode == MODE_IN_WORMHOLE) {
			this.missionTicks++;
			this.entityData.set(DATA_MISSION_TICKS, this.missionTicks);
			if (this.missionTicks >= TRANSIT_DURATION_TICKS) {
				executeRemotePlanetMission(level);
				if (this.targetCorePos != null) {
					this.setPos(this.targetCorePos.getX() + 0.5, this.targetCorePos.getY() - 1.2, this.targetCorePos.getZ() + 0.5);
					level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 28, 0.6, 0.6, 0.6, 0.10);
					level.playSound(null, this.targetCorePos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.95f, 1.15f);
				}
				this.entityData.set(DATA_MODE, MODE_RETURNING);
			}
			return;
		}

		if (mode == MODE_RETURNING) {
			Vec3 home = this.homePos != null
				? new Vec3(this.homePos.getX() + 0.5, this.homePos.getY() + 0.4, this.homePos.getZ() + 0.5)
				: this.position();
			Vec3 diff = home.subtract(this.position());
			double dist = diff.length();
			if (dist <= 0.45) {
				this.setPos(home.x, home.y, home.z);
				this.entityData.set(DATA_MODE, MODE_IDLE);
				level.playSound(null, this.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 0.7f, 1.55f);
				return;
			}
			Vec3 step = diff.normalize().scale(Math.min(dist, 0.28));
			this.setPos(this.getX() + step.x, this.getY() + step.y, this.getZ() + step.z);
			this.setYRot((float) (Math.toDegrees(Math.atan2(-step.x, step.z))));
		}
	}

	private void executeRemotePlanetMission(ServerLevel originLevel) {
		MinecraftServer server = originLevel.getServer();
		ServerPlayer owner = this.ownerId != null ? server.getPlayerList().getPlayer(this.ownerId) : null;
		ServerLevel destLevel = server.getLevel(ResourceKey.create(Registries.DIMENSION, this.missionRoute.dimensionId()));
		if (destLevel == null) {
			return;
		}

		ExoplanetLandmarkBuilder.ensureLandmarkBuilt(destLevel, this.missionRoute);
		StarshipLandingCalculator.LandingSite site = StarshipLandingCalculator.findNaturalLandingSite(destLevel, this.missionRoute);
		BlockPos relayBase = new BlockPos(site.x() + 6, site.y(), site.z() + 6);
		destLevel.getChunk(relayBase.getX() >> 4, relayBase.getZ() >> 4);

		// Mode 3: Remote Outpost Construction if carrying >= 16 Lead Concrete (or Hull Plating) + Cargo Locker
		int structuralBlocks = countItem(ModBlocks.LEAD_CONCRETE.asItem()) + countItem(ModBlocks.STARSHIP_HULL_PLATING.asItem());
		int lockers = countItem(ModBlocks.STARSHIP_CARGO_LOCKER.asItem());
		if (structuralBlocks >= 16 && lockers >= 1) {
			consumeFromCargo(ModBlocks.STARSHIP_CARGO_LOCKER.asItem(), 1);
			int left = 16;
			left -= consumeFromCargo(ModBlocks.LEAD_CONCRETE.asItem(), left);
			if (left > 0) {
				consumeFromCargo(ModBlocks.STARSHIP_HULL_PLATING.asItem(), left);
			}
			BlockPos lockerPos = buildRemoteEmergencyShelter(destLevel, relayBase);
			transferRemainingCargoToLocker(destLevel, lockerPos);
			if (owner != null) {
				owner.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.drone_built_outpost",
						Component.translatable(this.missionRoute.translationKey()),
						relayBase.getX(), relayBase.getY(), relayBase.getZ()
					).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
					false
				);
			}
			return;
		}

		// Mode 2: Cargo Relay Transfer (deliver outbound cargo to remote relay locker & collect any return items)
		if (cargoStackCount() > 0) {
			BlockPos lockerPos = ensureRemoteRelayLocker(destLevel, relayBase);
			int moved = transferRemainingCargoToLocker(destLevel, lockerPos);
			if (owner != null) {
				owner.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.drone_cargo_delivered",
						moved,
						Component.translatable(this.missionRoute.translationKey()),
						lockerPos.getX(), lockerPos.getY(), lockerPos.getZ()
					).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
					false
				);
			}
			return;
		}

		// Mode 1: Autonomous Survey Probe (collect native planetary sample + telemetry scan!)
		addSurveySamplesForRoute(this.missionRoute);
		var grav = ExoplanetGravityCalculator.evaluate(this.missionRoute, destLevel.getDayTime());
		var haz = ExoplanetHazardCalculator.evaluate(this.missionRoute.dimensionId(), site.y(), true, this.missionRoute == ExoplanetRoute.PELAGIA_9, false, false);
		int tempC = haz != null ? Math.round(haz.ambientCelsius()) : 20;
		if (owner != null) {
			owner.displayClientMessage(
				Component.translatable(
					"message.galacticpurpose.drone_survey_complete",
					Component.translatable(this.missionRoute.translationKey()),
					tempC,
					String.format("%.2f", grav.effectiveG())
				).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				false
			);
		}
	}

	private void addSurveySamplesForRoute(ExoplanetRoute route) {
		switch (route) {
			case HEPHAESTUS_IV -> {
				this.cargo.addItem(new ItemStack(ModItems.RAW_IGNIS, 3));
				this.cargo.addItem(new ItemStack(ModItems.THERMIUM_CRYSTAL, 2));
				this.cargo.addItem(new ItemStack(ModBlocks.EMBER_CAP_MUSHROOM, 2));
			}
			case PELAGIA_9 -> {
				this.cargo.addItem(new ItemStack(ModBlocks.LUMINESCENT_SEA_POD, 3));
				this.cargo.addItem(new ItemStack(ModBlocks.ABYSSAL_CORALSTONE, 4));
				this.cargo.addItem(new ItemStack(ModItems.RAW_DRIFTER_FILLET, 2));
			}
			case NYX_0 -> {
				this.cargo.addItem(new ItemStack(ModItems.QUANTUM_CRYSTAL, 2));
				this.cargo.addItem(new ItemStack(ModBlocks.FROZEN_QUANTUM_SPIRE, 2));
				this.cargo.addItem(new ItemStack(ModBlocks.FROST_OBSIDIAN, 4));
			}
			case SANCTUARY -> {
				this.cargo.addItem(new ItemStack(ModBlocks.SANCTUARY_BLOSSOM, 3));
				this.cargo.addItem(new ItemStack(ModItems.AETHER_FRUIT, 2));
				this.cargo.addItem(new ItemStack(ModItems.RAW_ARK_TITANIUM, 2));
			}
		}
		syncCargoCount();
	}

	private BlockPos ensureRemoteRelayLocker(ServerLevel dest, BlockPos base) {
		BlockPos lockerPos = base.above();
		if (!dest.getBlockState(lockerPos).is(ModBlocks.STARSHIP_CARGO_LOCKER)) {
			dest.setBlock(base, ModBlocks.STARSHIP_HULL_PLATING.defaultBlockState(), Block.UPDATE_ALL);
			dest.setBlock(lockerPos, ModBlocks.STARSHIP_CARGO_LOCKER.defaultBlockState(), Block.UPDATE_ALL);
			dest.setBlock(lockerPos.above(), ModBlocks.STARSHIP_LIGHT_STRIP.defaultBlockState(), Block.UPDATE_ALL);
		}
		return lockerPos;
	}

	private BlockPos buildRemoteEmergencyShelter(ServerLevel dest, BlockPos base) {
		BlockState wall = ModBlocks.LEAD_CONCRETE.defaultBlockState();
		BlockState glass = ModBlocks.LEADED_GLASS.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				for (int dy = 0; dy <= 3; dy++) {
					BlockPos p = base.offset(dx, dy, dz);
					boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
					if (dy == 0 || dy == 3) {
						dest.setBlock(p, (dy == 3 && dx == 0 && dz == 0) ? glass : wall, Block.UPDATE_ALL);
					} else if (edge) {
						boolean window = (dy == 2) && (dx == 0 || dz == 0) && !(dx == 0 && dz == 2);
						dest.setBlock(p, window ? glass : wall, Block.UPDATE_ALL);
					} else {
						dest.setBlock(p, air, Block.UPDATE_ALL);
					}
				}
			}
		}
		dest.setBlock(base.offset(0, 1, 2), ModBlocks.LEADED_DOOR.defaultBlockState()
			.setValue(DoorBlock.FACING, Direction.NORTH)
			.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER)
			.setValue(DoorBlock.OPEN, false), Block.UPDATE_ALL);
		dest.setBlock(base.offset(0, 2, 2), ModBlocks.LEADED_DOOR.defaultBlockState()
			.setValue(DoorBlock.FACING, Direction.NORTH)
			.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)
			.setValue(DoorBlock.OPEN, false), Block.UPDATE_ALL);
		BlockPos lockerPos = base.offset(0, 1, -1);
		dest.setBlock(lockerPos, ModBlocks.STARSHIP_CARGO_LOCKER.defaultBlockState(), Block.UPDATE_ALL);
		dest.setBlock(base.offset(1, 2, -1), ModBlocks.STARSHIP_LIGHT_STRIP.defaultBlockState(), Block.UPDATE_ALL);
		return lockerPos;
	}

	private int transferRemainingCargoToLocker(ServerLevel dest, BlockPos lockerPos) {
		if (!(dest.getBlockEntity(lockerPos) instanceof StarshipCargoLockerBlockEntity locker)) {
			return 0;
		}
		int movedStacks = 0;
		for (int i = 0; i < this.cargo.getContainerSize(); i++) {
			ItemStack st = this.cargo.getItem(i);
			if (st.isEmpty()) {
				continue;
			}
			ItemStack remaining = insertIntoLocker(locker, st.copy());
			if (remaining.getCount() < st.getCount()) {
				movedStacks++;
			}
			this.cargo.setItem(i, remaining);
		}
		locker.setChanged();
		syncCargoCount();
		return movedStacks;
	}

	private static ItemStack insertIntoLocker(StarshipCargoLockerBlockEntity locker, ItemStack stack) {
		for (int s = 0; s < locker.getContainerSize() && !stack.isEmpty(); s++) {
			ItemStack existing = locker.getItem(s);
			if (existing.isEmpty()) {
				locker.setItem(s, stack.copy());
				return ItemStack.EMPTY;
			}
			if (ItemStack.isSameItemSameComponents(existing, stack) && existing.getCount() < existing.getMaxStackSize()) {
				int add = Math.min(stack.getCount(), existing.getMaxStackSize() - existing.getCount());
				existing.grow(add);
				stack.shrink(add);
			}
		}
		return stack;
	}

	private int countItem(net.minecraft.world.item.Item item) {
		int total = 0;
		for (int i = 0; i < this.cargo.getContainerSize(); i++) {
			ItemStack st = this.cargo.getItem(i);
			if (st.is(item)) {
				total += st.getCount();
			}
		}
		return total;
	}

	private int consumeFromCargo(net.minecraft.world.item.Item item, int amount) {
		int consumed = 0;
		for (int i = 0; i < this.cargo.getContainerSize() && consumed < amount; i++) {
			ItemStack st = this.cargo.getItem(i);
			if (st.is(item)) {
				int take = Math.min(st.getCount(), amount - consumed);
				st.shrink(take);
				consumed += take;
			}
		}
		syncCargoCount();
		return consumed;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		this.entityData.set(DATA_MODE, tag.getInt("Mode"));
		this.missionTicks = tag.getInt("MissionTicks");
		this.entityData.set(DATA_MISSION_TICKS, this.missionTicks);
		if (tag.contains("HomeX")) {
			this.homePos = new BlockPos(tag.getInt("HomeX"), tag.getInt("HomeY"), tag.getInt("HomeZ"));
		}
		if (tag.contains("CoreX")) {
			this.targetCorePos = new BlockPos(tag.getInt("CoreX"), tag.getInt("CoreY"), tag.getInt("CoreZ"));
		}
		ExoplanetRoute[] routes = ExoplanetRoute.values();
		this.missionRoute = routes[Math.max(0, Math.min(routes.length - 1, tag.getInt("Route")))];
		if (tag.hasUUID("Owner")) {
			this.ownerId = tag.getUUID("Owner");
		}
		HolderLookup.Provider registries = this.level().registryAccess();
		NonNullList<ItemStack> loaded = NonNullList.withSize(9, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(tag, loaded, registries);
		for (int i = 0; i < 9; i++) {
			this.cargo.setItem(i, loaded.get(i));
		}
		syncCargoCount();
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		tag.putInt("Mode", droneMode());
		tag.putInt("MissionTicks", this.missionTicks);
		if (this.homePos != null) {
			tag.putInt("HomeX", this.homePos.getX());
			tag.putInt("HomeY", this.homePos.getY());
			tag.putInt("HomeZ", this.homePos.getZ());
		}
		if (this.targetCorePos != null) {
			tag.putInt("CoreX", this.targetCorePos.getX());
			tag.putInt("CoreY", this.targetCorePos.getY());
			tag.putInt("CoreZ", this.targetCorePos.getZ());
		}
		tag.putInt("Route", this.missionRoute.ordinal());
		if (this.ownerId != null) {
			tag.putUUID("Owner", this.ownerId);
		}
		NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
		for (int i = 0; i < 9; i++) {
			items.set(i, this.cargo.getItem(i));
		}
		ContainerHelper.saveAllItems(tag, items, this.level().registryAccess());
	}
}
