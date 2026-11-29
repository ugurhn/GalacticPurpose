package com.galacticpurpose.entity;

import com.galacticpurpose.block.WormholeCoreBlockEntity;
import com.galacticpurpose.exoplanet.ExoplanetLandmarkBuilder;
import com.galacticpurpose.item.LeadEnergyCellItem;
import com.galacticpurpose.item.StarshipFuelCellItem;
import com.galacticpurpose.menu.StarshipMenu;
import com.galacticpurpose.network.ClientSoundEventPayload;
import com.galacticpurpose.registry.ModEntities;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.ship.OrbitalTransitManager;
import com.galacticpurpose.ship.StarshipFlightPhysics;
import com.galacticpurpose.ship.StarshipLandingCalculator;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import com.galacticpurpose.wormhole.WormholeLinkCalculator;
import com.galacticpurpose.wormhole.WormholeLinkRegistry;
import com.galacticpurpose.wormhole.WormholeState;
import com.galacticpurpose.wormhole.WormholeTier;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.TicketType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Full-Scale Horizontal Delta-Wing Horizon Lander (~16 x 11 x 5 blocks matching the walkable orbital deck!):
 * - Launches from an unobstructed diagonal Magnetic Runway via [Space x2] (or [G]) -> 10s countdown -> catapult into Wormhole
 * - Realistic aerodynamic forward-vector takeoff & orbital climb:
 *     pitch follows smooth x^1.2 lift curve, forward speed accelerates along x^1.5, flies STRICTLY along nose vector
 *     with ZERO Y=320 ceiling stall!
 * - Smooth automated propulsive natural-terrain descent (zero blocky vanilla smoke/fire spam — uses 3D volumetric renderer FX!)
 * - Origin Wormhole live link verification & 27-slot persistent Cargo Bay
 */
public class InterstellarShipEntity extends Entity implements ExtendedScreenHandlerFactory<Integer> {
	public static final int MODE_PARKED = 0;
	public static final int MODE_COUNTDOWN = 1;
	public static final int MODE_RUNWAY_LAUNCH = 2;
	public static final int MODE_ORBITAL_ASCENT = 3;
	public static final int MODE_AUTO_DESCENT = 4;
	public static final int MODE_RELOCATING = 5;
	public static final int MODE_MANUAL_FLIGHT = 6;

	public static final int FLAG_VTOL = 1 << 0;
	public static final int FLAG_GEAR_DOWN = 1 << 1;
	public static final int FLAG_STALLING = 1 << 2;
	public static final int FLAG_FLAMEOUT = 1 << 3;
	public static final int FLAG_HIGH_SINK = 1 << 4;
	public static final int FLAG_HOVER = 1 << 5;

	public static final int MAX_PASSENGERS = 4;
	public static final int MAX_FUEL = 4000;
	public static final long MAX_ENERGY = 500_000L;
	public static final float MAX_HULL_INTEGRITY = 100.0f;
	private static final TicketType<ChunkPos> RELOCATE_TICKET = TicketType.create(
		"galacticpurpose_relocate",
		Comparator.comparingLong(ChunkPos::toLong),
		240
	);

	private static final EntityDataAccessor<Integer> DATA_MODE =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_FUEL =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_ENERGY_K =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_LEG_DEPLOY =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> DATA_HYDRO_PONTOON =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_LINK_STATUS =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_THRUST =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_PITCH_DEG =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> DATA_COUNTDOWN_TICKS =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_ASCENT_TICKS =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DATA_GROUND_ALT =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_VECTOR_ANGLE =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_ROLL_DEG =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_THROTTLE =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DATA_HULL_INTEGRITY =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> DATA_FLIGHT_FLAGS =
		SynchedEntityData.defineId(InterstellarShipEntity.class, EntityDataSerializers.INT);

	private float clientPitchO = 0.0f;
	private float clientRollO = 0.0f;
	private float clientLegDeployO = 1.0f;
	private float clientVectorAngleO = 0.0f;
	private float clientThrustO = 0.0f;

	// 27 Cargo slots + Slot 27 = Fuel Cell Intake + Slot 28 = Energy Cell Intake
	private final SimpleContainer inventory = new SimpleContainer(29);
	private long energyStored = 250_000L;
	private ResourceLocation originDimId;
	private BlockPos originCorePos;
	private double targetLandingY = 70.0;
	private double targetLandingX = 0.0;
	private double targetLandingZ = 0.0;
	private boolean hasLandingTarget = false;
	private double landingDirX = 0.0;
	private double landingDirZ = -1.0;
	private double landingFwdSpeed = 1.15;
	private double landingVertSpeed = -0.52;
	private double launchOriginY = 70.0;
	private int countdownTicks = 0;
	private int launchTicks = 0;
	private int ascentTicks = 0;
	private boolean countdownForExoplanet = false;
	private boolean interplanetaryTransfer = false;
	private boolean emergencyExoplanetReturn = false;
	private float desiredLaunchYaw = Float.NaN;
	private BlockPos lockedWormholeCorePos = null;
	private double relocateTargetX = 0.0;
	private double relocateTargetY = 70.0;
	private double relocateTargetZ = 0.0;
	private double relocatePeakY = 95.0;
	private double relocateBrakeDist = 26.0;
	private double relocateFwdSpeed = 0.0;
	private double relocateVertSpeed = 0.0;
	private int relocateSubPhase = 0;
	private int relocateTicks = 0;
	private int relocateFuelTotal = 0;
	private int relocateFuelBurned = 0;
	private double relocateInitialDist = 1.0;
	private int relocateTurnSign = 1;
	private int ascentFuelBurned = 0;
	private double extVelX = 0.0;
	private double extVelY = 0.0;
	private double extVelZ = 0.0;
	private UUID relocateCommanderId = null;
	private float manualYawRate = 0.0f;
	private float manualPitchRate = 0.0f;
	private float manualRollRate = 0.0f;
	private float manualEngineSpool = 0.0f;
	private boolean manualVtolMode = true;
	private boolean manualGearDown = true;
	private boolean manualHoverMode = false;
	private UUID lastManualPilotId = null;
	private boolean lastManualPilotCreative = false;
	private float inputPitch = 0.0f;
	private float inputRoll = 0.0f;
	private float inputYawRcs = 0.0f;
	private float inputThrottleDelta = 0.0f;
	private int lastInputTick = -100;
	private double manualFuelBurnAccum = 0.0;
	private int impactCooldownTicks = 0;
	private int safeGroundTicks = 0;

	public InterstellarShipEntity(EntityType<? extends InterstellarShipEntity> type, Level level) {
		super(type, level);
		this.blocksBuilding = true;
		this.setNoGravity(true);
	}

	public static InterstellarShipEntity spawnParked(
		ServerLevel level, double x, double y, double z, float yawDeg, int initialFuel, boolean hydroPontoon
	) {
		return spawnParked(level, x, y, z, yawDeg, initialFuel, 250_000L, hydroPontoon);
	}

	public static InterstellarShipEntity spawnParked(
		ServerLevel level, double x, double y, double z, float yawDeg, int initialFuel, long initialEnergy, boolean hydroPontoon
	) {
		InterstellarShipEntity ship = new InterstellarShipEntity(ModEntities.INTERSTELLAR_SHIP, level);
		ship.setPos(x, y, z);
		ship.setYRot(yawDeg);
		ship.yRotO = yawDeg;
		ship.entityData.set(DATA_MODE, MODE_PARKED);
		ship.entityData.set(DATA_FUEL, Mth.clamp(initialFuel, 0, MAX_FUEL));
		ship.energyStored = Mth.clamp(initialEnergy, 0L, MAX_ENERGY);
		ship.entityData.set(DATA_ENERGY_K, (int) (ship.energyStored / 1000L));
		ship.entityData.set(DATA_LEG_DEPLOY, 1.0f);
		ship.entityData.set(DATA_HYDRO_PONTOON, hydroPontoon);
		ship.entityData.set(DATA_PITCH_DEG, 0.0f);
		ship.entityData.set(DATA_VECTOR_ANGLE, 0.0f);
		ship.entityData.set(DATA_GROUND_ALT, 0.0f);
		ship.targetLandingY = y;
		level.addFreshEntity(ship);
		return ship;
	}

	public static InterstellarShipEntity spawnParked(
		ServerLevel level, double x, double y, double z, int initialFuel, boolean hydroPontoon
	) {
		return spawnParked(level, x, y, z, 0.0f, initialFuel, 250_000L, hydroPontoon);
	}

	public static InterstellarShipEntity spawnForAutoDescent(
		ServerLevel level,
		double x, double startY, double z,
		double landingY, boolean hydroPontoon,
		int fuelUnits, long energyStored,
		CompoundTag cargoTag, HolderLookup.Provider registries,
		ResourceLocation originDimId, BlockPos originCorePos
	) {
		// High-altitude atmospheric glide (~11-13 seconds cinematic entry from +118m sky!)
		double approachSpawnX = x;
		double approachSpawnZ = z + 148.0;
		double approachSpawnY = Math.min(level.getMaxBuildHeight() - 10.0, landingY + 118.0);
		keepCorridorChunksEntityTicking(level, x, z);
		keepCorridorChunksEntityTicking(level, x, z + 74.0);
		keepCorridorChunksEntityTicking(level, approachSpawnX, approachSpawnZ);
		float approachYaw = computeYawFacingTarget(approachSpawnX, approachSpawnZ, x, z);

		InterstellarShipEntity ship = new InterstellarShipEntity(ModEntities.INTERSTELLAR_SHIP, level);
		ship.setPos(approachSpawnX, approachSpawnY, approachSpawnZ);
		ship.setYRot(approachYaw);
		ship.yRotO = approachYaw;
		ship.entityData.set(DATA_MODE, MODE_AUTO_DESCENT);
		ship.entityData.set(DATA_FUEL, Mth.clamp(fuelUnits, 0, MAX_FUEL));
		ship.entityData.set(DATA_LEG_DEPLOY, 0.0f);
		ship.entityData.set(DATA_HYDRO_PONTOON, hydroPontoon);
		ship.entityData.set(DATA_PITCH_DEG, -18.0f);
		ship.entityData.set(DATA_VECTOR_ANGLE, 0.0f);
		ship.entityData.set(DATA_GROUND_ALT, (float) Math.max(0.0, approachSpawnY - landingY));
		ship.energyStored = Mth.clamp(energyStored, 0L, MAX_ENERGY);
		ship.entityData.set(DATA_ENERGY_K, (int) (ship.energyStored / 1000L));
		ship.targetLandingY = landingY;
		ship.targetLandingX = x;
		ship.targetLandingZ = z;
		ship.hasLandingTarget = true;
		ship.landingDirX = 0.0;
		ship.landingDirZ = -1.0;
		ship.landingFwdSpeed = 1.08;
		ship.landingVertSpeed = -0.68;
		ship.originDimId = originDimId;
		ship.originCorePos = originCorePos;
		ship.importCargoTag(cargoTag, registries);
		level.addFreshEntity(ship);
		return ship;
	}

	/**
	 * Spawns the Horizon Lander emerging STRAIGHT OUT of the Origin Colossal Wormhole sphere
	 * and smoothly braking onto the runway/apron ahead of the Wormhole (never dropping from the sky!).
	 */
	public static InterstellarShipEntity spawnForWormholeExit(
		ServerLevel level,
		BlockPos wormholeCorePos,
		double landX, double landY, double landZ,
		int fuelUnits, long energyStored,
		CompoundTag cargoTag, HolderLookup.Provider registries,
		ResourceLocation originDimId
	) {
		double cx = wormholeCorePos.getX() + 0.5;
		double cz = wormholeCorePos.getZ() + 0.5;
		double dx = landX - cx;
		double dz = landZ - cz;
		double dist = Math.max(1.0, Math.hypot(dx, dz));
		double dirX = dx / dist;
		double dirZ = dz / dist;

		// Emerge cleanly from the front rim of the Colossal Wormhole sphere heading straight outward!
		double startX = cx + dirX * 9.5;
		double startZ = cz + dirZ * 9.5;
		double startY = Math.max(landY + 4.0, wormholeCorePos.getY() + 0.5);
		keepCorridorChunksEntityTicking(level, startX, startZ);
		keepCorridorChunksEntityTicking(level, landX, landZ);
		float exitYaw = computeYawFacingTarget(startX, startZ, landX, landZ);

		InterstellarShipEntity ship = new InterstellarShipEntity(ModEntities.INTERSTELLAR_SHIP, level);
		ship.setPos(startX, startY, startZ);
		ship.setYRot(exitYaw);
		ship.yRotO = exitYaw;
		ship.entityData.set(DATA_MODE, MODE_AUTO_DESCENT);
		ship.entityData.set(DATA_FUEL, Mth.clamp(fuelUnits, 0, MAX_FUEL));
		ship.entityData.set(DATA_LEG_DEPLOY, 0.0f);
		ship.entityData.set(DATA_HYDRO_PONTOON, false);
		ship.entityData.set(DATA_PITCH_DEG, -6.0f);
		ship.entityData.set(DATA_VECTOR_ANGLE, 45.0f);
		ship.entityData.set(DATA_GROUND_ALT, (float) Math.max(0.0, startY - landY));
		ship.energyStored = Mth.clamp(energyStored, 0L, MAX_ENERGY);
		ship.entityData.set(DATA_ENERGY_K, (int) (ship.energyStored / 1000L));
		ship.targetLandingY = landY;
		ship.targetLandingX = landX;
		ship.targetLandingZ = landZ;
		ship.hasLandingTarget = true;
		ship.landingDirX = dirX;
		ship.landingDirZ = dirZ;
		ship.landingFwdSpeed = 1.05;
		ship.landingVertSpeed = -0.22;
		ship.originDimId = originDimId;
		ship.originCorePos = wormholeCorePos;
		ship.importCargoTag(cargoTag, registries);
		level.addFreshEntity(ship);
		return ship;
	}

	public static BlockPos findNearestColossalWormhole(ServerLevel level, BlockPos origin, int radiusChunks, boolean requireOpen) {
		int cx = origin.getX() >> 4;
		int cz = origin.getZ() >> 4;
		BlockPos best = null;
		double bestDistSq = 112.0 * 112.0;
		for (int dx = -radiusChunks; dx <= radiusChunks; dx++) {
			for (int dz = -radiusChunks; dz <= radiusChunks; dz++) {
				if (!level.hasChunk(cx + dx, cz + dz)) {
					continue;
				}
				LevelChunk chunk = level.getChunk(cx + dx, cz + dz);
				for (BlockEntity be : chunk.getBlockEntities().values()) {
					if (be instanceof WormholeCoreBlockEntity core && core.activeTier() == WormholeTier.COLOSSAL) {
						if (requireOpen && core.wormholeState() != WormholeState.OPEN) {
							continue;
						}
						double dSq = core.getBlockPos().distSqr(origin);
						if (dSq < bestDistSq) {
							bestDistSq = dSq;
							best = core.getBlockPos().immutable();
						}
					}
				}
			}
		}
		return best;
	}

	public static float computeYawFacingTarget(double fromX, double fromZ, double toX, double toZ) {
		double dx = toX - fromX;
		double dz = toZ - fromZ;
		return (float) Math.toDegrees(Math.atan2(-dx, dz));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_MODE, MODE_PARKED);
		builder.define(DATA_FUEL, 2000);
		builder.define(DATA_ENERGY_K, 250);
		builder.define(DATA_LEG_DEPLOY, 1.0f);
		builder.define(DATA_HYDRO_PONTOON, false);
		builder.define(DATA_LINK_STATUS, WormholeLinkCalculator.LinkStatus.UNLINKED.ordinal());
		builder.define(DATA_THRUST, 0.0f);
		builder.define(DATA_PITCH_DEG, 0.0f);
		builder.define(DATA_COUNTDOWN_TICKS, 0);
		builder.define(DATA_ASCENT_TICKS, 0);
		builder.define(DATA_GROUND_ALT, 0.0f);
		builder.define(DATA_VECTOR_ANGLE, 0.0f);
		builder.define(DATA_ROLL_DEG, 0.0f);
		builder.define(DATA_THROTTLE, 0.0f);
		builder.define(DATA_HULL_INTEGRITY, MAX_HULL_INTEGRITY);
		builder.define(DATA_FLIGHT_FLAGS, FLAG_VTOL | FLAG_GEAR_DOWN);
	}

	public int shipMode() { return this.entityData.get(DATA_MODE); }
	public int fuelUnits() { return this.entityData.get(DATA_FUEL); }
	public long energyStored() { return this.energyStored; }
	public int energyKilo() { return this.entityData.get(DATA_ENERGY_K); }
	public float legDeploy() { return this.entityData.get(DATA_LEG_DEPLOY); }
	public boolean hydroPontoon() { return this.entityData.get(DATA_HYDRO_PONTOON); }
	public float thrustVisual() { return this.entityData.get(DATA_THRUST); }
	public float pitchDeg() { return this.entityData.get(DATA_PITCH_DEG); }
	public float rollDeg() { return this.entityData.get(DATA_ROLL_DEG); }
	public float throttle() { return this.entityData.get(DATA_THROTTLE); }
	public float hullIntegrity() { return this.entityData.get(DATA_HULL_INTEGRITY); }
	public int flightFlags() { return this.entityData.get(DATA_FLIGHT_FLAGS); }
	public boolean isVtolModeSynced() { return (flightFlags() & FLAG_VTOL) != 0; }
	public boolean isGearDownSynced() { return (flightFlags() & FLAG_GEAR_DOWN) != 0; }
	public boolean isStallingSynced() { return (flightFlags() & FLAG_STALLING) != 0; }
	public boolean isFlameoutSynced() { return (flightFlags() & FLAG_FLAMEOUT) != 0; }
	public boolean isHighSinkSynced() { return (flightFlags() & FLAG_HIGH_SINK) != 0; }
	public boolean isHoverModeSynced() { return (flightFlags() & FLAG_HOVER) != 0; }
	public float clientPitchO() { return this.clientPitchO; }
	public float clientRollO() { return this.clientRollO; }
	public float clientLegDeployO() { return this.clientLegDeployO; }
	public float clientVectorAngleO() { return this.clientVectorAngleO; }
	public float clientThrustO() { return this.clientThrustO; }
	public int ascentFuelBurned() { return this.ascentFuelBurned; }
	public int syncedCountdownTicks() { return this.entityData.get(DATA_COUNTDOWN_TICKS); }
	public int syncedAscentTicks() { return this.entityData.get(DATA_ASCENT_TICKS); }
	public float groundAltitude() { return this.entityData.get(DATA_GROUND_ALT); }
	public float syncedVectorAngle() { return this.entityData.get(DATA_VECTOR_ANGLE); }
	public boolean hasLandingTarget() { return this.hasLandingTarget; }
	public double targetLandingX() { return this.targetLandingX; }
	public double targetLandingZ() { return this.targetLandingZ; }
	public ResourceLocation originDimId() { return this.originDimId; }
	public BlockPos originCorePos() { return this.originCorePos; }
	public SimpleContainer inventory() { return this.inventory; }

	public long addEnergy(long amount) {
		if (amount <= 0L || this.energyStored >= MAX_ENERGY) {
			return 0L;
		}
		long added = Math.min(amount, MAX_ENERGY - this.energyStored);
		this.energyStored += added;
		this.entityData.set(DATA_ENERGY_K, (int) (this.energyStored / 1000L));
		return added;
	}

	public float repairHull(float amount) {
		if (amount <= 0.0f) {
			return 0.0f;
		}
		float cur = hullIntegrity();
		float next = Math.min(MAX_HULL_INTEGRITY, cur + amount);
		if (next > cur) {
			this.entityData.set(DATA_HULL_INTEGRITY, next);
			return next - cur;
		}
		return 0.0f;
	}

	public WormholeLinkCalculator.LinkStatus syncedLinkStatus() {
		WormholeLinkCalculator.LinkStatus[] vals = WormholeLinkCalculator.LinkStatus.values();
		int ord = this.entityData.get(DATA_LINK_STATUS);
		return (ord >= 0 && ord < vals.length) ? vals[ord] : WormholeLinkCalculator.LinkStatus.UNLINKED;
	}

	public void setOriginLink(ResourceLocation dimId, BlockPos corePos) {
		this.originDimId = dimId;
		this.originCorePos = corePos != null ? corePos.immutable() : null;
	}

	public void addFuel(int amount) {
		this.entityData.set(DATA_FUEL, Mth.clamp(fuelUnits() + amount, 0, MAX_FUEL));
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (!this.level().isClientSide && player instanceof ServerPlayer serverPlayer) {
			ItemStack held = player.getItemInHand(hand);
			if (held.getItem() instanceof com.galacticpurpose.item.StarshipFlightDirectorItem) {
				com.galacticpurpose.item.StarshipFlightDirectorItem.bindShip(held, this, serverPlayer);
				return InteractionResult.SUCCESS;
			}
			if (held.getItem() instanceof StarshipFuelCellItem fuelCell && fuelUnits() < MAX_FUEL) {
				addFuel(fuelCell.fuelValue());
				if (!player.isCreative()) {
					held.shrink(1);
				}
				this.level().playSound(null, this.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 0.9f, 1.25f);
				serverPlayer.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_refueled", fuelUnits(), MAX_FUEL)
						.withStyle(ChatFormatting.GREEN),
					true
				);
				return InteractionResult.SUCCESS;
			}
			float repairAmt = hullRepairAmount(held);
			if (repairAmt > 0.0f && hullIntegrity() < MAX_HULL_INTEGRITY) {
				float nextHull = Math.min(MAX_HULL_INTEGRITY, hullIntegrity() + repairAmt);
				this.entityData.set(DATA_HULL_INTEGRITY, nextHull);
				if (!player.isCreative()) {
					held.shrink(1);
				}
				this.level().playSound(null, this.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.7f, 1.38f);
				if (this.level() instanceof ServerLevel sl) {
					sl.sendParticles(
						net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
						this.getX(), this.getY() + 1.6, this.getZ(), 14, 1.6, 0.7, 1.6, 0.08
					);
				}
				serverPlayer.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_repaired", Math.round(nextHull))
						.withStyle(ChatFormatting.GREEN),
					true
				);
				return InteractionResult.SUCCESS;
			}
			if (player.isShiftKeyDown()) {
				openStarshipScreen(serverPlayer);
				return InteractionResult.SUCCESS;
			}
			if (this.canAddPassenger(player)) {
				boolean asPilot = this.getPassengers().isEmpty();
				if (player.startRiding(this)) {
					player.setYRot(this.getYRot());
					serverPlayer.displayClientMessage(
						Component.translatable(asPilot
							? "message.galacticpurpose.ship_boarded"
							: "message.galacticpurpose.ship_boarded_passenger"
						).withStyle(ChatFormatting.AQUA),
						true
					);
				}
			} else {
				serverPlayer.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_full", MAX_PASSENGERS).withStyle(ChatFormatting.YELLOW),
					true
				);
			}
		}
		return InteractionResult.sidedSuccess(this.level().isClientSide);
	}

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		return this.getPassengers().size() < MAX_PASSENGERS;
	}

	public List<ServerPlayer> collectSeatedCrew(ServerPlayer preferredLead) {
		List<ServerPlayer> crew = new ArrayList<>();
		Set<UUID> seen = new LinkedHashSet<>();
		if (preferredLead != null && preferredLead.isAlive() && seen.add(preferredLead.getUUID())) {
			crew.add(preferredLead);
		}
		for (Entity p : this.getPassengers()) {
			if (p instanceof ServerPlayer sp && sp.isAlive() && seen.add(sp.getUUID())) {
				crew.add(sp);
			}
		}
		return crew;
	}

	private void forEachSeatedPlayer(Consumer<ServerPlayer> action) {
		for (Entity p : this.getPassengers()) {
			if (p instanceof ServerPlayer sp && sp.isAlive()) {
				action.accept(sp);
			}
		}
	}

	public void openStarshipScreen(ServerPlayer player) {
		player.openMenu(this);
	}

	public WormholeLinkCalculator.LaunchDecision tryStartLaunchSequence(ServerPlayer pilot) {
		if (!(this.level() instanceof ServerLevel serverLevel)) {
			return WormholeLinkCalculator.LaunchDecision.ABORTED_NO_LINK;
		}
		if (pilot != null && this.getFirstPassenger() != null && pilot != this.getFirstPassenger()) {
			pilot.displayClientMessage(
				Component.translatable("message.galacticpurpose.ship_pilot_only").withStyle(ChatFormatting.YELLOW),
				true
			);
			return WormholeLinkCalculator.LaunchDecision.ABORTED_NO_LINK;
		}
		int curMode = shipMode();
		if (curMode != MODE_PARKED) {
			return WormholeLinkCalculator.LaunchDecision.READY;
		}

		ExoplanetRoute currentPlanet = ExoplanetRoute.fromDimensionId(serverLevel.dimension().location());
		boolean onExoplanet = currentPlanet != null;

		if (!onExoplanet) {
			BlockPos openCore = findNearestColossalWormhole(serverLevel, this.blockPosition(), 7, true);
			if (openCore == null) {
				BlockPos anyCore = findNearestColossalWormhole(serverLevel, this.blockPosition(), 7, false);
				if (anyCore != null) {
					sendSoundEvent(pilot, ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.72f, 1.0f);
					pilot.displayClientMessage(
						Component.translatable("message.galacticpurpose.ship_wormhole_not_open")
							.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
						false
					);
					return WormholeLinkCalculator.LaunchDecision.ABORTED_WORMHOLE_OFFLINE;
				}
				// Standalone Interplanetary Earth <-> Mars transfer when no Colossal Wormhole is nearby!
				boolean onOverworld = serverLevel.dimension().equals(Level.OVERWORLD);
				boolean onMars = com.galacticpurpose.compat.SpaceCompatManager.get().isMars(serverLevel);
				if (onOverworld || onMars) {
					int transferCost = 400;
					if (fuelUnits() < transferCost && !pilot.isCreative()) {
						sendSoundEvent(pilot, ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.72f, 1.05f);
						pilot.displayClientMessage(
							Component.translatable("message.galacticpurpose.ship_abort_no_fuel", transferCost)
								.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
							false
						);
						return WormholeLinkCalculator.LaunchDecision.ABORTED_NO_FUEL;
					}
					this.interplanetaryTransfer = true;
					this.countdownForExoplanet = true;
					this.launchOriginY = this.getY();
					this.countdownTicks = 0;
					this.ascentTicks = 0;
					this.entityData.set(DATA_COUNTDOWN_TICKS, 0);
					this.entityData.set(DATA_ASCENT_TICKS, 0);
					this.entityData.set(DATA_MODE, MODE_COUNTDOWN);
					this.entityData.set(DATA_THRUST, 0.30f);
					sendSoundEvent(pilot, ClientSoundEventPayload.EVENT_COUNTDOWN_PING, 0.65f, 1.0f);
					pilot.displayClientMessage(
						Component.translatable(onOverworld
							? "message.galacticpurpose.ship_mars_transfer_ignited"
							: "message.galacticpurpose.ship_earth_return_ignited"
						).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
						false
					);
					return WormholeLinkCalculator.LaunchDecision.READY;
				}
				sendSoundEvent(pilot, ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.72f, 1.0f);
				pilot.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_no_wormhole_ahead")
						.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
					false
				);
				return WormholeLinkCalculator.LaunchDecision.ABORTED_NO_LINK;
			}

			if (serverLevel.getBlockEntity(openCore) instanceof WormholeCoreBlockEntity be && be.selectedRoute() == null) {
				sendSoundEvent(pilot, ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.72f, 1.0f);
				pilot.displayClientMessage(
					Component.translatable("message.galacticpurpose.wormhole_no_card_standby")
						.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
					false
				);
				return WormholeLinkCalculator.LaunchDecision.ABORTED_NO_LINK;
			}
			// Smoothly slew toward the Colossal Wormhole during the 10-second countdown instead of teleport-snapping yaw!
			this.desiredLaunchYaw = computeYawFacingTarget(this.getX(), this.getZ(), openCore.getX() + 0.5, openCore.getZ() + 0.5);
			this.lockedWormholeCorePos = openCore;
			this.interplanetaryTransfer = false;
			this.emergencyExoplanetReturn = false;
			this.countdownForExoplanet = false;
			this.launchOriginY = this.getY();
			this.countdownTicks = 0;
			this.launchTicks = 0;
			this.entityData.set(DATA_COUNTDOWN_TICKS, 0);
			this.entityData.set(DATA_MODE, MODE_COUNTDOWN);
			this.entityData.set(DATA_THRUST, 0.30f);
			sendSoundEvent(pilot, ClientSoundEventPayload.EVENT_COUNTDOWN_PING, 0.65f, 1.0f);
			pilot.displayClientMessage(
				Component.translatable("message.galacticpurpose.ship_runway_countdown_started")
					.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				false
			);
			return WormholeLinkCalculator.LaunchDecision.READY;
		}

		// Auto-recover home Wormhole link if this lander was spawned/crafted on the exoplanet (prevents softlocks!)
		WormholeLinkRegistry linkReg = WormholeLinkRegistry.get(serverLevel.getServer());
		WormholeLinkCalculator.LinkStatus liveStatus = linkReg.queryLiveStatus(
			serverLevel.getServer(), this.originDimId, this.originCorePos
		);
		if (liveStatus != WormholeLinkCalculator.LinkStatus.OPEN) {
			WormholeLinkRegistry.LinkEntry autoLink = linkReg.findAnyOpenLink(serverLevel.getServer());
			if (autoLink != null) {
				this.originDimId = autoLink.dimId();
				this.originCorePos = autoLink.corePos();
				liveStatus = WormholeLinkCalculator.LinkStatus.OPEN;
				pilot.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_autolinked_home")
						.withStyle(ChatFormatting.AQUA),
					false
				);
			}
		}
		this.entityData.set(DATA_LINK_STATUS, liveStatus.ordinal());

		WormholeLinkCalculator.LaunchDecision decision =
			WormholeLinkCalculator.evaluateOrbitalLaunch(true, liveStatus, fuelUnits());

		if (decision == WormholeLinkCalculator.LaunchDecision.ABORTED_NO_FUEL && !pilot.isCreative()) {
			sendSoundEvent(pilot, ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.72f, 1.05f);
			pilot.displayClientMessage(
				Component.translatable("message.galacticpurpose.ship_abort_no_fuel", WormholeLinkCalculator.REQUIRED_ORBITAL_LAUNCH_FUEL)
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				false
			);
			return decision;
		}
		if (decision == WormholeLinkCalculator.LaunchDecision.ABORTED_WORMHOLE_OFFLINE
			|| decision == WormholeLinkCalculator.LaunchDecision.ABORTED_NO_LINK) {
			// Emergency Deep-Space Return fallback (600 Fuel) so players can NEVER get permanently trapped on an exoplanet!
			int emergencyCost = 600;
			if (fuelUnits() < emergencyCost && !pilot.isCreative()) {
				sendSoundEvent(pilot, ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.75f, 0.90f);
				pilot.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_emergency_need_fuel", emergencyCost)
						.withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
					false
				);
				return decision;
			}
			this.emergencyExoplanetReturn = true;
			this.countdownForExoplanet = true;
			this.interplanetaryTransfer = false;
			this.desiredLaunchYaw = Float.NaN;
			this.launchOriginY = this.getY();
			this.countdownTicks = 0;
			this.ascentTicks = 0;
			this.entityData.set(DATA_COUNTDOWN_TICKS, 0);
			this.entityData.set(DATA_ASCENT_TICKS, 0);
			this.entityData.set(DATA_MODE, MODE_COUNTDOWN);
			this.entityData.set(DATA_THRUST, 0.30f);
			sendSoundEvent(pilot, ClientSoundEventPayload.EVENT_COUNTDOWN_PING, 0.65f, 1.0f);
			pilot.displayClientMessage(
				Component.translatable("message.galacticpurpose.ship_emergency_return_ignited")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				false
			);
			return WormholeLinkCalculator.LaunchDecision.READY;
		}

		this.emergencyExoplanetReturn = false;
		this.desiredLaunchYaw = Float.NaN;
		this.countdownForExoplanet = true;
		this.interplanetaryTransfer = false;
		this.launchOriginY = this.getY();
		this.countdownTicks = 0;
		this.ascentTicks = 0;
		this.entityData.set(DATA_COUNTDOWN_TICKS, 0);
		this.entityData.set(DATA_ASCENT_TICKS, 0);
		this.entityData.set(DATA_MODE, MODE_COUNTDOWN);
		this.entityData.set(DATA_THRUST, 0.30f);
		sendSoundEvent(pilot, ClientSoundEventPayload.EVENT_COUNTDOWN_PING, 0.65f, 1.0f);
		pilot.displayClientMessage(
			Component.translatable("message.galacticpurpose.ship_launch_ignited")
				.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
			false
		);
		return decision;
	}

	public int relocateSubPhase() {
		return this.relocateSubPhase;
	}

	public int relocateTicks() {
		return this.relocateTicks;
	}

	public void consumeFuelUnits(int units) {
		if (units > 0) {
			this.entityData.set(DATA_FUEL, Math.max(0, fuelUnits() - units));
		}
	}

	public boolean tryStartRelocationFlight(ServerPlayer commander, double targetX, double targetY, double targetZ) {
		if (!(this.level() instanceof ServerLevel serverLevel)) {
			return false;
		}
		if (shipMode() != MODE_PARKED) {
			if (commander != null) {
				commander.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_relocate_busy").withStyle(ChatFormatting.YELLOW),
					true
				);
			}
			return false;
		}

		double dx = targetX - this.getX();
		double dy = targetY - this.getY();
		double dz = targetZ - this.getZ();
		double horizDist = Math.hypot(dx, dz);
		double totalDist = Math.sqrt(dx * dx + dy * dy + dz * dz);

		if (horizDist < 6.0) {
			if (commander != null) {
				sendSoundEvent(commander, ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.65f, 1.0f);
				commander.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_relocate_too_close").withStyle(ChatFormatting.GOLD),
					false
				);
			}
			return false;
		}
		if (totalDist > WormholeLinkCalculator.MAX_RELOCATION_DISTANCE) {
			if (commander != null) {
				sendSoundEvent(commander, ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.70f, 0.95f);
				commander.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_relocate_too_far", (int) WormholeLinkCalculator.MAX_RELOCATION_DISTANCE)
						.withStyle(ChatFormatting.RED),
					false
				);
			}
			return false;
		}

		int fuelCost = WormholeLinkCalculator.computeRelocationFuelCost(totalDist);
		if (fuelUnits() < fuelCost) {
			if (commander != null) {
				sendSoundEvent(commander, ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.72f, 1.05f);
				commander.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_relocate_no_fuel", fuelCost, fuelUnits())
						.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
					false
				);
			}
			return false;
		}

		double maxCorridorY = Math.max(this.getY(), targetY);
		for (int s = 1; s <= 6; s++) {
			double t = s / 7.0;
			int sx = Mth.floor(Mth.lerp(t, this.getX(), targetX));
			int sz = Mth.floor(Mth.lerp(t, this.getZ(), targetZ));
			serverLevel.getChunk(sx >> 4, sz >> 4);
			maxCorridorY = Math.max(maxCorridorY, serverLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz));
		}

		this.relocatePeakY = Math.max(
			Math.max(this.getY(), targetY) + Mth.clamp(horizDist * 0.28, 12.0, 44.0),
			maxCorridorY + 14.0
		);
		float initYaw = computeYawFacingTarget(this.getX(), this.getZ(), targetX, targetZ);
		float initYawErr = Mth.wrapDegrees(initYaw - this.getYRot());
		this.relocateTurnSign = initYawErr >= 0.0f ? 1 : -1;
		double minBrake = Math.abs(initYawErr) > 100.0f ? 18.0 : Math.min(18.0, horizDist * 0.52);
		this.relocateBrakeDist = Mth.clamp(horizDist * 0.44, minBrake, 38.0);
		this.relocateTargetX = targetX;
		this.relocateTargetY = targetY;
		this.relocateTargetZ = targetZ;
		this.targetLandingX = targetX;
		this.targetLandingY = targetY;
		this.targetLandingZ = targetZ;
		this.hasLandingTarget = true;
		this.launchOriginY = this.getY();
		this.relocateSubPhase = 0;
		this.relocateTicks = 0;
		this.relocateFuelTotal = fuelCost;
		this.relocateFuelBurned = 0;
		this.relocateInitialDist = Math.max(1.0, horizDist);
		this.relocateFwdSpeed = 0.0;
		this.relocateVertSpeed = 0.0;
		this.relocateCommanderId = commander != null ? commander.getUUID() : null;

		this.yRotO = this.getYRot();
		this.entityData.set(DATA_MODE, MODE_RELOCATING);
		this.entityData.set(DATA_THRUST, 0.25f);
		this.entityData.set(DATA_PITCH_DEG, 0.0f);
		this.entityData.set(DATA_ROLL_DEG, 0.0f);
		this.entityData.set(DATA_VECTOR_ANGLE, 0.0f);
		keepCorridorChunksEntityTicking(serverLevel, this.getX(), this.getZ());
		keepCorridorChunksEntityTicking(serverLevel, targetX, targetZ);
		float initYawRad = (float) Math.toRadians(this.getYRot());
		double turnClearX = this.getX() - Math.sin(initYawRad) * 28.0;
		double turnClearZ = this.getZ() + Math.cos(initYawRad) * 28.0;
		keepCorridorChunksEntityTicking(serverLevel, turnClearX, turnClearZ);

		if (commander != null) {
			sendSoundEvent(commander, ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE, 0.68f, 1.08f);
			commander.displayClientMessage(
				Component.translatable(
					"message.galacticpurpose.ship_relocate_launched",
					Mth.floor(targetX), Mth.floor(targetY), Mth.floor(targetZ), fuelCost
				).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				false
			);
		}
		return true;
	}

	@Override
	public void tick() {
		this.clientPitchO = pitchDeg();
		this.clientRollO = rollDeg();
		this.clientLegDeployO = legDeploy();
		this.clientVectorAngleO = syncedVectorAngle();
		this.clientThrustO = thrustVisual();
		super.tick();
		this.resetFallDistance();

		if (this.level().isClientSide) {
			spawnClientFlightParticles();
			return;
		}

		if (this.level() instanceof ServerLevel serverLevel) {
			intakeFuelAndEnergySlots();
			if (serverLevel.getGameTime() % 20L == 0L) {
				WormholeLinkCalculator.LinkStatus st = WormholeLinkRegistry.get(serverLevel.getServer())
					.queryLiveStatus(serverLevel.getServer(), this.originDimId, this.originCorePos);
				this.entityData.set(DATA_LINK_STATUS, st.ordinal());
			}

			int mode = shipMode();
			if (mode == MODE_AUTO_DESCENT) {
				tickAutoDescent(serverLevel);
			} else if (mode == MODE_COUNTDOWN) {
				tickCountdown(serverLevel);
			} else if (mode == MODE_RUNWAY_LAUNCH) {
				tickRunwayLaunch(serverLevel);
			} else if (mode == MODE_ORBITAL_ASCENT) {
				tickOrbitalAscent(serverLevel);
			} else if (mode == MODE_RELOCATING) {
				tickRelocating(serverLevel);
			} else if (mode == MODE_MANUAL_FLIGHT) {
				tickManualFlight(serverLevel);
			} else {
				stepParkedGravityAndBlast(serverLevel);
			}
		}
	}

	private void spawnClientFlightParticles() {
		float thrust = thrustVisual();
		int mode = shipMode();
		if (thrust <= 0.04f && mode == MODE_PARKED) {
			return;
		}
		float yawRad = (float) Math.toRadians(this.getYRot());
		float pitchRad = (float) Math.toRadians(pitchDeg());
		float vecRad = (float) Math.toRadians(syncedVectorAngle());
		double fwdX = -Math.sin(yawRad);
		double fwdZ = Math.cos(yawRad);
		double rightX = Math.cos(yawRad);
		double rightZ = Math.sin(yawRad);

		// Exhaust direction combining ship pitch & vectoring nozzle angle
		double totalAngle = pitchRad + vecRad;
		double exHoriz = -Math.cos(totalAngle);
		double exY = -Math.sin(totalAngle);
		double exX = fwdX * exHoriz;
		double exZ = fwdZ * exHoriz;

		double[] nozzleXs = {-4.8, -2.0, 2.0, 4.8};
		if (thrust > 0.05f) {
			for (double nx : nozzleXs) {
				if (this.random.nextFloat() > 0.65f) {
					continue;
				}
				double px = this.getX() + rightX * nx - fwdX * 5.6;
				double py = this.getY() + 1.65 - Math.sin(pitchRad) * 2.2;
				double pz = this.getZ() + rightZ * nx - fwdZ * 5.6;
				double spd = 0.45 + thrust * 0.75;
				this.level().addParticle(
					com.galacticpurpose.registry.ModParticles.PLASMA_PLUME,
					px, py, pz,
					exX * spd + (this.random.nextDouble() - 0.5) * 0.14,
					exY * spd + (this.random.nextDouble() - 0.5) * 0.14,
					exZ * spd + (this.random.nextDouble() - 0.5) * 0.14
				);
			}
		}

		// Launchpad dust wash / ocean spray when near ground under thrust
		float alt = groundAltitude();
		if (thrust > 0.12f && alt < 14.0f) {
			int count = mode == MODE_COUNTDOWN ? 4 : 7;
			for (int i = 0; i < count; i++) {
				double ang = this.random.nextDouble() * Math.PI * 2.0;
				double r = 2.0 + this.random.nextDouble() * 4.5;
				double ox = Math.cos(ang);
				double oz = Math.sin(ang);
				this.level().addParticle(
					hydroPontoon()
						? net.minecraft.core.particles.ParticleTypes.SPLASH
						: net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE,
					this.getX() + ox * r,
					this.getY() - Math.min(alt, 6.0) + 0.35,
					this.getZ() + oz * r,
					ox * (0.28 + thrust * 0.35),
					0.06 + this.random.nextDouble() * 0.08,
					oz * (0.28 + thrust * 0.35)
				);
			}
		}

		// Atmospheric re-entry thermal embers around nose & heatshield during upper descent or supersonic climb
		if ((mode == MODE_AUTO_DESCENT && alt > 12.0f) || (mode == MODE_ORBITAL_ASCENT && syncedAscentTicks() > 90 && syncedAscentTicks() < 280)) {
			for (int i = 0; i < 4; i++) {
				double rx = (this.random.nextDouble() - 0.5) * 4.2;
				double rz = 3.2 + this.random.nextDouble() * 4.5;
				this.level().addParticle(
					com.galacticpurpose.registry.ModParticles.REENTRY_EMBER,
					this.getX() + rightX * rx + fwdX * rz,
					this.getY() + 1.0 + this.random.nextDouble() * 1.4,
					this.getZ() + rightZ * rx + fwdZ * rz,
					-fwdX * 0.55 + (this.random.nextDouble() - 0.5) * 0.18,
					0.12 + this.random.nextDouble() * 0.18,
					-fwdZ * 0.55 + (this.random.nextDouble() - 0.5) * 0.18
				);
			}
		}

		// Damaged hull smoke & electrical sparks when hull integrity drops below 40%
		float hull = hullIntegrity();
		if (hull < 40.0f && this.random.nextFloat() < (40.0f - hull) / 45.0f) {
			double ox = (this.random.nextDouble() - 0.5) * 4.5;
			double oz = (this.random.nextDouble() - 0.5) * 5.0;
			this.level().addParticle(
				net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE,
				this.getX() + ox, this.getY() + 1.8, this.getZ() + oz,
				0.0, 0.09, 0.0
			);
			if (hull < 25.0f && this.random.nextInt(3) == 0) {
				this.level().addParticle(
					net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
					this.getX() + ox, this.getY() + 1.6, this.getZ() + oz,
					(this.random.nextDouble() - 0.5) * 0.2, 0.12, (this.random.nextDouble() - 0.5) * 0.2
				);
			}
		}
	}

	public static float hullRepairAmount(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0.0f;
		}
		if (stack.is(net.minecraft.world.item.Items.IRON_INGOT)) {
			return 15.0f;
		}
		if (stack.is(com.galacticpurpose.registry.ModBlocks.STARSHIP_HULL_PLATING.asItem())) {
			return 35.0f;
		}
		if (stack.is(com.galacticpurpose.registry.ModBlocks.ARK_TITANIUM_PLATING.asItem())) {
			return 50.0f;
		}
		return 0.0f;
	}

	public void receiveManualPilotInput(Player pilot, com.galacticpurpose.network.StarshipInputPayload payload) {
		if (!(this.level() instanceof ServerLevel sl) || pilot != this.getFirstPassenger()) {
			return;
		}
		if (sl.dimension().equals(OrbitalTransitManager.ORBITAL_TRANSIT_KEY)) {
			return;
		}
		this.inputPitch = Mth.clamp(payload.pitchInput(), -1.0f, 1.0f);
		this.inputRoll = Mth.clamp(payload.rollInput(), -1.0f, 1.0f);
		this.inputYawRcs = Mth.clamp(payload.yawRcsInput(), -1.0f, 1.0f);
		this.inputThrottleDelta = Mth.clamp(payload.throttleDelta(), -1.0f, 1.0f);
		this.lastInputTick = this.tickCount;
		this.lastManualPilotId = pilot.getUUID();
		this.lastManualPilotCreative = pilot.isCreative();

		// Raising throttle from PARKED ignites manual hybrid VTOL / spaceplane flight!
		if (shipMode() == MODE_PARKED && this.inputThrottleDelta > 0.1f) {
			if (fuelUnits() <= 0 && !pilot.isCreative()) {
				if (pilot instanceof ServerPlayer sp) {
					sendSoundEvent(sp, ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.65f, 1.05f);
				}
				pilot.displayClientMessage(
					Component.translatable("message.galacticpurpose.manual_no_fuel").withStyle(ChatFormatting.GOLD),
					true
				);
				return;
			}
			this.manualVtolMode = true;
			this.manualGearDown = true;
			this.manualHoverMode = false;
			this.manualYawRate = 0.0f;
			this.manualPitchRate = 0.0f;
			this.manualRollRate = 0.0f;
			this.manualEngineSpool = 0.12f;
			this.safeGroundTicks = 0;
			this.entityData.set(DATA_THROTTLE, 0.16f);
			this.entityData.set(DATA_VECTOR_ANGLE, Math.max(syncedVectorAngle(), 70.0f));
			this.entityData.set(DATA_MODE, MODE_MANUAL_FLIGHT);
			this.entityData.set(DATA_FLIGHT_FLAGS, FLAG_VTOL | FLAG_GEAR_DOWN);
			pilot.displayClientMessage(
				Component.translatable("message.galacticpurpose.manual_flight_engaged").withStyle(ChatFormatting.AQUA),
				true
			);
		}
	}

	public void handlePilotAction(Player pilot, int actionId) {
		if (pilot != this.getFirstPassenger()) {
			return;
		}
		int mode = shipMode();
		if (mode != MODE_MANUAL_FLIGHT && mode != MODE_PARKED) {
			return;
		}
		switch (actionId) {
			case com.galacticpurpose.network.StarshipActionPayload.ACTION_TOGGLE_VECTOR_MODE -> {
				this.manualVtolMode = !this.manualVtolMode;
				if (!this.manualVtolMode) {
					this.manualHoverMode = false;
				}
				updateFlightFlags(false, false, false);
				this.level().playSound(null, this.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.85f, this.manualVtolMode ? 0.85f : 1.25f);
				pilot.displayClientMessage(
					Component.translatable(this.manualVtolMode
						? "message.galacticpurpose.vector_vtol"
						: "message.galacticpurpose.vector_cruise"
					).withStyle(this.manualVtolMode ? ChatFormatting.AQUA : ChatFormatting.GOLD),
					true
				);
			}
			case com.galacticpurpose.network.StarshipActionPayload.ACTION_TOGGLE_HOVER_MODE -> {
				if (mode != MODE_MANUAL_FLIGHT) {
					return;
				}
				this.manualHoverMode = !this.manualHoverMode;
				if (this.manualHoverMode) {
					this.manualVtolMode = true;
					if (pilot instanceof ServerPlayer sp) {
						sendSoundEvent(sp, ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE, 0.58f, 1.12f);
					}
				}
				updateFlightFlags(false, false, false);
				pilot.displayClientMessage(
					Component.translatable(this.manualHoverMode
						? "message.galacticpurpose.hover_mode_on"
						: "message.galacticpurpose.hover_mode_off"
					).withStyle(this.manualHoverMode ? ChatFormatting.GREEN : ChatFormatting.YELLOW, ChatFormatting.BOLD),
					true
				);
			}
			case com.galacticpurpose.network.StarshipActionPayload.ACTION_ENGAGE_MANUAL_AUTO_LAND -> {
				if (mode == MODE_MANUAL_FLIGHT && this.level() instanceof ServerLevel sl) {
					engageManualAutoLand(sl, pilot, false);
				}
			}
			case com.galacticpurpose.network.StarshipActionPayload.ACTION_TOGGLE_LANDING_GEAR -> {
				if (mode == MODE_PARKED) {
					pilot.displayClientMessage(
						Component.translatable("message.galacticpurpose.gear_locked_ground").withStyle(ChatFormatting.YELLOW),
						true
					);
					return;
				}
				this.manualGearDown = !this.manualGearDown;
				updateFlightFlags(false, false, false);
				this.level().playSound(null, this.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.9f, this.manualGearDown ? 0.78f : 1.18f);
				pilot.displayClientMessage(
					Component.translatable(this.manualGearDown
						? "message.galacticpurpose.gear_deployed"
						: "message.galacticpurpose.gear_retracted"
					).withStyle(ChatFormatting.AQUA),
					true
				);
			}
			case com.galacticpurpose.network.StarshipActionPayload.ACTION_CUT_THROTTLE -> {
				this.manualHoverMode = false;
				this.entityData.set(DATA_THROTTLE, 0.0f);
				this.inputThrottleDelta = 0.0f;
				updateFlightFlags(false, false, false);
				pilot.displayClientMessage(
					Component.translatable("message.galacticpurpose.throttle_cutoff").withStyle(ChatFormatting.YELLOW),
					true
				);
			}
		}
	}

	/**
	 * Scans around the ship for the nearest flat, safe, unobstructed landing clearing (or calm water)
	 * and hands off smoothly into MODE_AUTO_DESCENT so the ship safely lands itself!
	 */
	public boolean engageManualAutoLand(ServerLevel level, Player activePilot, boolean fromBailout) {
		boolean creative = (activePilot != null && activePilot.isCreative()) || this.lastManualPilotCreative;
		if (fuelUnits() <= 0 && !creative) {
			if (activePilot != null) {
				activePilot.displayClientMessage(
					Component.translatable("message.galacticpurpose.manual_no_fuel").withStyle(ChatFormatting.RED),
					true
				);
			}
			return false;
		}
		StarshipLandingCalculator.LandingSite site =
			StarshipLandingCalculator.findNearestSuitableLandingSpot(level, this.getX(), this.getZ(), 48);
		double tx = site.x() + 0.5;
		double ty = site.y();
		double tz = site.z() + 0.5;
		double dx = tx - this.getX();
		double dz = tz - this.getZ();
		double dist = Math.hypot(dx, dz);

		double dirX;
		double dirZ;
		if (dist > 2.0) {
			dirX = dx / dist;
			dirZ = dz / dist;
		} else {
			double yawRad = Math.toRadians(this.getYRot());
			dirX = -Math.sin(yawRad);
			dirZ = Math.cos(yawRad);
		}
		Vec3 curVel = this.getDeltaMovement();
		this.targetLandingX = tx;
		this.targetLandingY = ty;
		this.targetLandingZ = tz;
		this.hasLandingTarget = true;
		this.landingDirX = dirX;
		this.landingDirZ = dirZ;
		this.landingFwdSpeed = Mth.clamp(curVel.x * dirX + curVel.z * dirZ, -0.25, 0.85);
		this.landingVertSpeed = Mth.clamp(curVel.y, -0.55, 0.25);
		this.manualHoverMode = false;
		this.manualGearDown = true;
		this.relocateCommanderId = activePilot != null ? activePilot.getUUID() : this.lastManualPilotId;
		this.entityData.set(DATA_HYDRO_PONTOON, site.hydroPontoon());
		this.entityData.set(DATA_MODE, MODE_AUTO_DESCENT);
		this.entityData.set(DATA_THRUST, 0.65f);
		updateFlightFlags(false, false, false);
		keepCorridorChunksEntityTicking(level, this.getX(), this.getZ());
		keepCorridorChunksEntityTicking(level, tx, tz);

		ServerPlayer notify = activePilot instanceof ServerPlayer sp
			? sp
			: (this.lastManualPilotId != null ? level.getServer().getPlayerList().getPlayer(this.lastManualPilotId) : null);
		if (notify != null) {
			sendSoundEvent(notify, ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE, 0.66f, 1.05f);
			notify.displayClientMessage(
				Component.translatable(
					fromBailout
						? "message.galacticpurpose.manual_bail_autoland"
						: "message.galacticpurpose.manual_autoland_engaged",
					site.x(), site.y(), site.z()
				).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				false
			);
		} else if (activePilot != null) {
			activePilot.displayClientMessage(
				Component.translatable("message.galacticpurpose.manual_autoland_engaged", site.x(), site.y(), site.z())
					.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				false
			);
		}
		return true;
	}

	private void updateFlightFlags(boolean stalling, boolean flameout, boolean highSink) {
		int flags = ((this.manualVtolMode || this.manualHoverMode) ? FLAG_VTOL : 0)
			| (this.manualGearDown ? FLAG_GEAR_DOWN : 0)
			| (stalling ? FLAG_STALLING : 0)
			| (flameout ? FLAG_FLAMEOUT : 0)
			| (highSink ? FLAG_HIGH_SINK : 0)
			| (this.manualHoverMode ? FLAG_HOVER : 0);
		this.entityData.set(DATA_FLIGHT_FLAGS, flags);
	}

	private void tickManualFlight(ServerLevel level) {
		if (this.impactCooldownTicks > 0) {
			this.impactCooldownTicks--;
		}
		Player pilot = this.getFirstPassenger() instanceof Player p ? p : null;
		ServerPlayer serverPilot = pilot instanceof ServerPlayer sp ? sp : null;
		if (pilot != null) {
			this.lastManualPilotId = pilot.getUUID();
			this.lastManualPilotCreative = pilot.isCreative();
		}
		boolean staleInput = (this.tickCount - this.lastInputTick) > 8;
		float pitchIn = (pilot != null && !staleInput) ? this.inputPitch : 0.0f;
		float rollIn = (pilot != null && !staleInput) ? this.inputRoll : 0.0f;
		float yawIn = (pilot != null && !staleInput) ? this.inputYawRcs : 0.0f;
		float thrDelta = (pilot != null && !staleInput) ? this.inputThrottleDelta : 0.0f;

		Vec3 curVel = this.getDeltaMovement();
		keepCorridorChunksEntityTicking(level, this.getX(), this.getZ());
		if (curVel.horizontalDistanceSqr() > 0.04) {
			keepCorridorChunksEntityTicking(level, this.getX() + curVel.x * 18.0, this.getZ() + curVel.z * 18.0);
		}

		// Smoothly extend/retract hydraulic landing skids
		float nextLeg = this.manualGearDown
			? Math.min(1.0f, legDeploy() + 0.08f)
			: Math.max(0.0f, legDeploy() - 0.08f);
		this.entityData.set(DATA_LEG_DEPLOY, nextLeg);

		// Altitude above terrain / ocean directly below belly
		double floorBelow = findManualSurfaceHeight(level, this.getX(), this.getZ(), this.getY() + 0.6);
		double agl = Math.max(0.0, this.getY() - floorBelow);
		boolean airborne = agl > 0.35;
		this.entityData.set(DATA_GROUND_ALT, (float) agl);

		if (pilot == null) {
			// Pilot dismounted mid-air -> autonomously locate the nearest suitable flat clearing & auto-land!
			if (agl > 1.5 && engageManualAutoLand(level, null, true)) {
				return;
			}
			// On ground or zero fuel: cut throttle and let gravity settle the ship
			this.manualHoverMode = false;
			this.entityData.set(DATA_THROTTLE, 0.0f);
		}

		boolean creativePilot = pilot != null && pilot.isCreative();
		boolean hasFuel = creativePilot || fuelUnits() > 0;
		var env = com.galacticpurpose.ship.StarshipManualFlightPhysics.PlanetFlightProfile.forDimension(level.dimension().location());
		var curState = new com.galacticpurpose.ship.StarshipManualFlightPhysics.FlightState(
			curVel.x, curVel.y, curVel.z,
			this.getYRot(), pitchDeg(), rollDeg(),
			this.manualYawRate, this.manualPitchRate, this.manualRollRate,
			throttle(), this.manualEngineSpool, syncedVectorAngle(), nextLeg, this.manualVtolMode, this.manualHoverMode
		);
		var step = com.galacticpurpose.ship.StarshipManualFlightPhysics.step(
			curState,
			new com.galacticpurpose.ship.StarshipManualFlightPhysics.PilotInput(pitchIn, rollIn, yawIn, thrDelta),
			env,
			hullIntegrity() / MAX_HULL_INTEGRITY,
			hasFuel,
			airborne
		);
		var ns = step.state();

		// Realistic throttle-coupled fuel consumption (~6.5/s full Cruise, ~8.0/s full VTOL/Hover, 0/s gliding!)
		if (!creativePilot && ns.engineSpool() > 0.02f && fuelUnits() > 0) {
			double burnPerTick = com.galacticpurpose.ship.StarshipManualFlightPhysics.computeFuelBurnRatePerSec(
				ns.engineSpool(), this.manualVtolMode || this.manualHoverMode
			) / 20.0;
			this.manualFuelBurnAccum += burnPerTick;
			if (this.manualFuelBurnAccum >= 1.0) {
				int units = (int) Math.floor(this.manualFuelBurnAccum);
				this.manualFuelBurnAccum -= units;
				consumeFuelUnits(units);
			}
		}

		double vx = ns.vx();
		double vy = ns.vy();
		double vz = ns.vz();
		float nextYaw = ns.yawDeg();
		float nextPitch = ns.pitchDeg();
		float nextRoll = ns.rollDeg();
		this.manualYawRate = ns.yawRate();
		this.manualPitchRate = ns.pitchRate();
		this.manualRollRate = ns.rollRate();
		this.manualEngineSpool = ns.engineSpool();

		// Soft ceiling guard in manual mode (use [G] for 120 km orbital escape!)
		double maxManualY = level.getMaxBuildHeight() + 96.0;
		if (this.getY() + vy > maxManualY && vy > 0.0) {
			vy = 0.0;
			if (pilot != null && this.tickCount % 60 == 0) {
				pilot.displayClientMessage(
					Component.translatable("message.galacticpurpose.manual_ceiling_hint").withStyle(ChatFormatting.AQUA),
					true
				);
			}
		}

		double nx = this.getX() + vx;
		double ny = this.getY() + vy;
		double nz = this.getZ() + vz;

		// 1. Multi-point floor / water touchdown check
		double sweptFloor = findParkedSupportFloorY(level, nx, nz, this.getY() + 0.55, ny - 0.10);
		boolean waterUnder = !level.getFluidState(BlockPos.containing(nx, sweptFloor - 0.25, nz)).isEmpty();
		boolean touchedGround = vy <= 0.0 && sweptFloor >= ny;

		if (touchedGround) {
			double impactSpeed = Math.sqrt(vx * vx + vy * vy + vz * vz);
			var outcome = com.galacticpurpose.ship.StarshipManualFlightPhysics.evaluateImpact(
				impactSpeed, vy, nextPitch, nextRoll, nextLeg
			);
			ny = sweptFloor;
			if (outcome.safeTouchdown()) {
				vy = 0.0;
				vx *= 0.86;
				vz *= 0.86;
				nextPitch = Mth.lerp(0.28f, nextPitch, 0.0f);
				nextRoll = Mth.lerp(0.28f, nextRoll, 0.0f);
				this.manualPitchRate *= 0.35f;
				this.manualRollRate *= 0.35f;
				this.entityData.set(DATA_HYDRO_PONTOON, waterUnder);
				double hSpd = Math.hypot(vx, vz);
				if (ns.throttle() <= 0.04f && hSpd <= 0.10) {
					this.safeGroundTicks++;
					if (this.safeGroundTicks >= 10) {
						this.setPos(nx, ny, nz);
						this.setDeltaMovement(Vec3.ZERO);
						this.setYRot(nextYaw);
						this.entityData.set(DATA_PITCH_DEG, 0.0f);
						this.entityData.set(DATA_ROLL_DEG, 0.0f);
						this.entityData.set(DATA_THROTTLE, 0.0f);
						this.entityData.set(DATA_THRUST, 0.0f);
						this.entityData.set(DATA_GROUND_ALT, 0.0f);
						this.entityData.set(DATA_MODE, MODE_PARKED);
						this.manualEngineSpool = 0.0f;
						this.safeGroundTicks = 0;
						updateFlightFlags(false, false, false);
						if (pilot != null) {
							if (serverPilot != null) {
								sendSoundEvent(serverPilot, ClientSoundEventPayload.EVENT_HYDRAULIC_TOUCHDOWN, 0.72f, 1.0f);
							}
							pilot.displayClientMessage(
								Component.translatable("message.galacticpurpose.manual_landed_safely")
									.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
								true
							);
						}
						return;
					}
				} else {
					this.safeGroundTicks = 0;
				}
			} else {
				this.safeGroundTicks = 0;
				vy = Math.abs(vy) * outcome.bounceRestitution();
				vx *= outcome.slideFriction();
				vz *= outcome.slideFriction();
				nextPitch = Mth.lerp(0.22f, nextPitch, 0.0f);
				nextRoll = Mth.lerp(0.22f, nextRoll, 0.0f);
				applyHullImpact(level, serverPilot, outcome.hullDamage(), nx, ny, nz);
			}
		} else {
			this.safeGroundTicks = 0;
			if (agl > 2.5) {
				this.entityData.set(DATA_HYDRO_PONTOON, false);
			}
		}

		// 2. 4-point outer hull probe check (Nose, Tail, Port Wingtip, Starboard Wingtip) against cliffs/walls!
		var basis = com.galacticpurpose.ship.StarshipManualFlightPhysics.computeBasis(nextYaw, nextPitch, nextRoll);
		double[][] probes = {
			{0.0, 1.35, 5.8},   // Nose
			{0.0, 1.35, -4.2},  // Tail
			{5.2, 1.35, -1.8},  // Port wingtip (+X local)
			{-5.2, 1.35, -1.8}  // Starboard wingtip (-X local)
		};
		double pushX = 0.0, pushY = 0.0, pushZ = 0.0;
		int wallHits = 0;
		float rollKick = 0.0f;
		float yawKick = 0.0f;
		for (int i = 0; i < probes.length; i++) {
			var wp = basis.localToWorld(probes[i][0], probes[i][1], probes[i][2]);
			BlockPos probePos = BlockPos.containing(nx + wp.x(), ny + wp.y(), nz + wp.z());
			var bs = level.getBlockState(probePos);
			if (!bs.getCollisionShape(level, probePos).isEmpty()) {
				wallHits++;
				double len = Math.max(0.5, Math.sqrt(wp.x() * wp.x() + wp.y() * wp.y() + wp.z() * wp.z()));
				pushX -= wp.x() / len;
				pushY -= wp.y() / len;
				pushZ -= wp.z() / len;
				if (i == 2) { rollKick += 4.5f; yawKick += 1.6f; }
				if (i == 3) { rollKick -= 4.5f; yawKick -= 1.6f; }
			}
		}
		if (wallHits > 0) {
			double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
			double pLen = Math.max(0.001, Math.sqrt(pushX * pushX + pushY * pushY + pushZ * pushZ));
			double pnx = pushX / pLen, pny = pushY / pLen, pnz = pushZ / pLen;
			double intoWall = vx * pnx + vy * pny + vz * pnz;
			if (intoWall < 0.0) {
				vx -= 1.32 * intoWall * pnx;
				vy -= 1.32 * intoWall * pny;
				vz -= 1.32 * intoWall * pnz;
			}
			vx *= 0.55;
			vy *= 0.65;
			vz *= 0.55;
			nx = this.getX() + pnx * 0.45 + vx * 0.3;
			ny = Math.max(sweptFloor, this.getY() + pny * 0.35 + vy * 0.3);
			nz = this.getZ() + pnz * 0.45 + vz * 0.3;
			this.manualRollRate = Mth.clamp(this.manualRollRate + rollKick, -4.5f, 4.5f);
			this.manualYawRate = Mth.clamp(this.manualYawRate + yawKick, -2.2f, 2.2f);
			var wallOutcome = com.galacticpurpose.ship.StarshipManualFlightPhysics.evaluateImpact(
				speed, vy, nextPitch, nextRoll, 0.0f
			);
			applyHullImpact(level, serverPilot, wallOutcome.hullDamage(), nx, ny + 1.2, nz);
		}

		// Apply final kinematics & synced HUD telemetry
		this.setPos(nx, ny, nz);
		this.setDeltaMovement(vx, vy, vz);
		this.setYRot(nextYaw);
		this.entityData.set(DATA_PITCH_DEG, nextPitch);
		this.entityData.set(DATA_ROLL_DEG, nextRoll);
		this.entityData.set(DATA_THROTTLE, ns.throttle());
		this.entityData.set(DATA_THRUST, step.effectiveThrustVisual());
		this.entityData.set(DATA_VECTOR_ANGLE, ns.vectorAngleDeg());
		updateFlightFlags(step.stalling(), step.flameout(), step.highSinkRate());

		// 3. Manual Colossal Wormhole Flight Capture: fly straight into an open linked Colossal Wormhole!
		if (serverPilot != null && this.tickCount % 4 == 0 && ExoplanetRoute.fromDimensionId(level.dimension().location()) == null) {
			BlockPos whCore = findNearestColossalWormhole(level, this.blockPosition(), 3, true);
			if (whCore != null && level.getBlockEntity(whCore) instanceof WormholeCoreBlockEntity be
				&& be.wormholeState() == WormholeState.OPEN && be.selectedRoute() != null) {
				double dist = Vec3.atCenterOf(whCore).distanceTo(this.position());
				if (dist <= be.activeTier().coreRadius() + 5.0) {
					OrbitalTransitManager.beginOutboundTransit(
						serverPilot, this, be.selectedRoute(), level.dimension().location(), whCore
					);
				}
			}
		}
	}

	private double findManualSurfaceHeight(ServerLevel level, double x, double z, double scanTopY) {
		double near = findParkedSupportFloorY(level, x, z, scanTopY, scanTopY - 24.0);
		if (near > Double.NEGATIVE_INFINITY) {
			return near;
		}
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
	}

	private void applyHullImpact(ServerLevel level, ServerPlayer pilot, float damage, double x, double y, double z) {
		if (damage <= 0.5f || this.impactCooldownTicks > 0) {
			return;
		}
		this.impactCooldownTicks = 12;
		float nextHull = Math.max(0.0f, hullIntegrity() - damage);
		this.entityData.set(DATA_HULL_INTEGRITY, nextHull);
		level.playSound(null, BlockPos.containing(x, y, z), SoundEvents.NETHERITE_BLOCK_FALL, SoundSource.PLAYERS, 1.8f, 0.65f);
		level.playSound(null, BlockPos.containing(x, y, z), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.85f, 0.72f);
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, x, y + 0.8, z, 18, 2.2, 0.6, 2.2, 0.18);
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + 0.5, z, 8, 1.8, 0.4, 1.8, 0.05);
		if (pilot != null) {
			sendSoundEvent(pilot, ClientSoundEventPayload.EVENT_ABORT_ALARM, 0.62f, 0.88f);
			pilot.displayClientMessage(
				Component.translatable("message.galacticpurpose.manual_hull_impact", Math.round(damage), Math.round(nextHull))
					.withStyle(nextHull < 35.0f ? ChatFormatting.RED : ChatFormatting.GOLD, ChatFormatting.BOLD),
				true
			);
		}
	}

	public void applyBlastImpulse(Vec3 impulse, float pitchKick, float rollKick) {
		if (this.level().isClientSide || this.level().dimension().equals(OrbitalTransitManager.ORBITAL_TRANSIT_KEY)) {
			return;
		}
		this.extVelX = Mth.clamp(this.extVelX + impulse.x, -1.8, 1.8);
		this.extVelY = Mth.clamp(this.extVelY + impulse.y, -1.8, 1.8);
		this.extVelZ = Mth.clamp(this.extVelZ + impulse.z, -1.8, 1.8);
		this.entityData.set(DATA_PITCH_DEG, Mth.clamp(pitchDeg() + pitchKick, -42.0f, 42.0f));
		this.entityData.set(DATA_ROLL_DEG, Mth.clamp(rollDeg() + rollKick, -55.0f, 55.0f));
		this.hurtMarked = true;
	}

	private double findParkedSupportFloorY(ServerLevel level, double baseX, double baseZ, double scanTopY, double scanBotY) {
		double[][] pts = {{0.0, 0.0}, {-1.85, -1.85}, {1.85, -1.85}, {-1.85, 1.85}, {1.85, 1.85}};
		double highest = Double.NEGATIVE_INFINITY;
		int yTop = Mth.floor(scanTopY + 0.15);
		int yBot = Math.max(level.getMinBuildHeight(), Mth.floor(scanBotY - 0.35));
		BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
		for (double[] pt : pts) {
			int bx = Mth.floor(baseX + pt[0]);
			int bz = Mth.floor(baseZ + pt[1]);
			for (int by = yTop; by >= yBot; by--) {
				mpos.set(bx, by, bz);
				net.minecraft.world.level.block.state.BlockState st = level.getBlockState(mpos);
				if (!st.getFluidState().isEmpty()) {
					highest = Math.max(highest, by + 0.90);
					break;
				}
				var shape = st.getCollisionShape(level, mpos);
				if (!shape.isEmpty()) {
					highest = Math.max(highest, by + shape.max(net.minecraft.core.Direction.Axis.Y));
					break;
				}
			}
		}
		return highest;
	}

	private void stepParkedGravityAndBlast(ServerLevel level) {
		this.entityData.set(DATA_LEG_DEPLOY, Math.min(1.0f, legDeploy() + 0.08f));
		this.entityData.set(DATA_THRUST, 0.0f);
		this.entityData.set(DATA_GROUND_ALT, 0.0f);

		if (level.dimension().equals(OrbitalTransitManager.ORBITAL_TRANSIT_KEY)) {
			this.setDeltaMovement(Vec3.ZERO);
			this.entityData.set(DATA_PITCH_DEG, Mth.lerp(0.2f, pitchDeg(), 0.0f));
			this.entityData.set(DATA_ROLL_DEG, Mth.lerp(0.2f, rollDeg(), 0.0f));
			return;
		}

		double immediateFloor = findParkedSupportFloorY(level, this.getX(), this.getZ(), this.getY(), this.getY() - 0.12);
		boolean hasImpulse = Math.abs(this.extVelX) > 0.012 || Math.abs(this.extVelY) > 0.012 || Math.abs(this.extVelZ) > 0.012;
		boolean unsupported = immediateFloor < this.getY() - 0.16;

		if (!unsupported && !hasImpulse) {
			this.extVelX = 0.0;
			this.extVelY = 0.0;
			this.extVelZ = 0.0;
			this.setDeltaMovement(Vec3.ZERO);
			this.entityData.set(DATA_PITCH_DEG, Mth.lerp(0.2f, pitchDeg(), 0.0f));
			this.entityData.set(DATA_ROLL_DEG, Mth.lerp(0.2f, rollDeg(), 0.0f));
			float curVec = syncedVectorAngle();
			this.entityData.set(DATA_VECTOR_ANGLE, curVec > 0.5f ? Mth.lerp(0.16f, curVec, 0.0f) : 0.0f);
			return;
		}

		double gravMul = Mth.clamp(
			com.galacticpurpose.exoplanet.ExoplanetGravityCalculator.evaluate(level.dimension().location(), level.getDayTime()).effectiveG(),
			0.35, 1.85
		);
		this.extVelY = Math.max(-1.85, this.extVelY - 0.055 * gravMul);
		this.extVelX *= 0.95;
		this.extVelZ *= 0.95;

		double nx = this.getX() + this.extVelX;
		double ny = this.getY() + this.extVelY;
		double nz = this.getZ() + this.extVelZ;
		double sweptFloor = findParkedSupportFloorY(level, nx, nz, this.getY() + 0.15, ny);

		if (this.extVelY <= 0.0 && sweptFloor >= ny) {
			double impactSpeed = -this.extVelY;
			this.setPos(nx, sweptFloor, nz);
			this.extVelX *= 0.35;
			this.extVelZ *= 0.35;
			this.extVelY = 0.0;
			this.setDeltaMovement(this.extVelX, 0.0, this.extVelZ);
			this.entityData.set(DATA_PITCH_DEG, Mth.lerp(0.30f, pitchDeg(), 0.0f));
			this.entityData.set(DATA_ROLL_DEG, Mth.lerp(0.30f, rollDeg(), 0.0f));
			if (impactSpeed > 0.28) {
				level.playSound(null, this.blockPosition(), SoundEvents.NETHERITE_BLOCK_FALL, SoundSource.PLAYERS, 1.8f, 0.72f);
				level.playSound(null, this.blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 1.4f, 0.75f);
			}
		} else {
			this.setPos(nx, ny, nz);
			this.setDeltaMovement(this.extVelX, this.extVelY, this.extVelZ);
			this.entityData.set(DATA_PITCH_DEG, Mth.lerp(0.06f, pitchDeg(), Mth.clamp((float) (this.extVelY * 14.0), -18.0f, 14.0f)));
			this.entityData.set(DATA_ROLL_DEG, Mth.lerp(0.06f, rollDeg(), 0.0f));
		}
	}

	private void intakeFuelAndEnergySlots() {
		ItemStack fuelSlot = this.inventory.getItem(27);
		if (fuelSlot.getItem() instanceof StarshipFuelCellItem fuelCell && fuelUnits() < MAX_FUEL) {
			fuelSlot.shrink(1);
			addFuel(fuelCell.fuelValue());
		}
		ItemStack energySlot = this.inventory.getItem(28);
		if (!energySlot.isEmpty() && this.energyStored < MAX_ENERGY) {
			if (energySlot.is(ModItems.CREATIVE_ENERGY_CELL)) {
				this.energyStored = MAX_ENERGY;
				this.entityData.set(DATA_ENERGY_K, (int) (this.energyStored / 1000L));
			} else if (energySlot.getItem() instanceof team.reborn.energy.api.base.SimpleEnergyItem cell) {
				long avail = cell.getStoredEnergy(energySlot);
				long move = Math.min(avail, Math.min(25_000L, MAX_ENERGY - this.energyStored));
				if (move > 0L) {
					cell.setStoredEnergy(energySlot, avail - move);
					this.energyStored += move;
					this.entityData.set(DATA_ENERGY_K, (int) (this.energyStored / 1000L));
				}
			}
		}

		// Active cabin life-support: recharge ALL seated crew members' powered suit chestplates from ship's RF reserve!
		if (this.energyStored >= 250L && !this.getPassengers().isEmpty()) {
			forEachSeatedPlayer(seatedPlayer -> {
				if (this.energyStored < 250L) {
					return;
				}
				ItemStack chest = seatedPlayer.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
				if (chest.is(ModItems.LEAD_CHESTPLATE) || chest.is(ModItems.THERMAL_CHESTPLATE) || chest.is(ModItems.PRESSURE_CHESTPLATE)) {
					long currentSuit = team.reborn.energy.api.base.SimpleEnergyItem.getStoredEnergyUnchecked(chest);
					long deficit = com.galacticpurpose.item.SuitEnergyHelper.SUIT_CAPACITY - currentSuit;
					if (deficit > 0L) {
						long transfer = Math.min(deficit, Math.min(250L, this.energyStored));
						team.reborn.energy.api.base.SimpleEnergyItem.setStoredEnergyUnchecked(chest, currentSuit + transfer);
						this.energyStored -= transfer;
						this.entityData.set(DATA_ENERGY_K, (int) (this.energyStored / 1000L));
					}
				}
			});
		}
	}

	private void tickCountdown(ServerLevel level) {
		this.countdownTicks++;
		this.entityData.set(DATA_COUNTDOWN_TICKS, this.countdownTicks);
		float spool = Mth.clamp(this.countdownTicks / (float) StarshipFlightPhysics.COUNTDOWN_TICKS, 0.0f, 1.0f);
		this.entityData.set(DATA_THRUST, 0.20f + spool * 0.65f);
		this.entityData.set(DATA_GROUND_ALT, 0.0f);
		// Stay rock-solid on landing skids during T-10 countdown (ZERO ground rotation — ship banks AFTER liftoff!)
		this.entityData.set(DATA_ROLL_DEG, 0.0f);
		// Slew vectoring thrusters cleanly back to 0° (full aft axial thrust) before liftoff!
		float curVec = syncedVectorAngle();
		this.entityData.set(DATA_VECTOR_ANGLE, curVec > 0.5f ? Mth.lerp(0.22f, curVec, 0.0f) : 0.0f);
		this.setDeltaMovement(Vec3.ZERO);

		if (!(this.getFirstPassenger() instanceof ServerPlayer pilot)) {
			this.entityData.set(DATA_MODE, MODE_PARKED);
			this.entityData.set(DATA_THRUST, 0.0f);
			this.countdownTicks = 0;
			this.entityData.set(DATA_COUNTDOWN_TICKS, 0);
			return;
		}

		if (this.countdownTicks < StarshipFlightPhysics.COUNTDOWN_TICKS && this.countdownTicks % 20 == 0) {
			int secLeft = StarshipFlightPhysics.countdownSecondsRemaining(this.countdownTicks);
			float pitch = secLeft <= 3 ? 1.18f : 1.0f;
			Component tickMsg = Component.translatable("message.galacticpurpose.ship_countdown_tick", secLeft)
				.withStyle(secLeft <= 3 ? ChatFormatting.GOLD : ChatFormatting.AQUA, ChatFormatting.BOLD);
			forEachSeatedPlayer(member -> {
				sendSoundEvent(member, ClientSoundEventPayload.EVENT_COUNTDOWN_PING, 0.64f, pitch);
				member.displayClientMessage(tickMsg, true);
			});
		}

		if (this.countdownTicks >= StarshipFlightPhysics.COUNTDOWN_TICKS) {
			this.entityData.set(DATA_THRUST, 1.0f);
			this.entityData.set(DATA_VECTOR_ANGLE, 0.0f);
			if (this.countdownForExoplanet) {
				this.ascentTicks = 0;
				this.ascentFuelBurned = 0;
				this.entityData.set(DATA_ASCENT_TICKS, 0);
				this.entityData.set(DATA_MODE, MODE_ORBITAL_ASCENT);
				Component msg = Component.translatable("message.galacticpurpose.ship_ascent_stage1")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
				forEachSeatedPlayer(member -> {
					sendSoundEvent(member, ClientSoundEventPayload.EVENT_IGNITION_GO, 0.72f, 1.0f);
					member.displayClientMessage(msg, false);
				});
			} else {
				this.launchTicks = 0;
				this.entityData.set(DATA_MODE, MODE_RUNWAY_LAUNCH);
				Component msg = Component.translatable("message.galacticpurpose.ship_runway_liftoff")
					.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
				forEachSeatedPlayer(member -> {
					sendSoundEvent(member, ClientSoundEventPayload.EVENT_IGNITION_GO, 0.72f, 1.0f);
					member.displayClientMessage(msg, true);
				});
			}
		}
	}

	private void tickRunwayLaunch(ServerLevel level) {
		this.launchTicks++;
		this.entityData.set(DATA_THRUST, 1.0f);
		// Lock vectoring thrusters straight aft (0°) during magnetic runway launch into the Colossal Wormhole!
		float curVec = syncedVectorAngle();
		this.entityData.set(DATA_VECTOR_ANGLE, curVec > 0.5f ? Mth.lerp(0.35f, curVec, 0.0f) : 0.0f);
		this.entityData.set(DATA_LEG_DEPLOY, Math.max(0.0f, legDeploy() - 0.10f));
		this.entityData.set(DATA_GROUND_ALT, (float) Math.max(0.0, this.getY() - this.launchOriginY));

		if (!(this.getFirstPassenger() instanceof ServerPlayer pilot)) {
			this.entityData.set(DATA_MODE, MODE_PARKED);
			this.entityData.set(DATA_THRUST, 0.0f);
			return;
		}

		BlockPos targetCore = this.lockedWormholeCorePos;
		WormholeCoreBlockEntity activeCore = null;
		if (targetCore != null && level.getBlockEntity(targetCore) instanceof WormholeCoreBlockEntity be
			&& be.wormholeState() == WormholeState.OPEN && be.activeTier() == WormholeTier.COLOSSAL) {
			activeCore = be;
		} else {
			BlockPos refound = findNearestColossalWormhole(level, this.blockPosition(), 7, true);
			if (refound != null && level.getBlockEntity(refound) instanceof WormholeCoreBlockEntity be) {
				targetCore = refound;
				this.lockedWormholeCorePos = refound;
				activeCore = be;
			}
		}

		double speed = StarshipFlightPhysics.computeRunwayLaunchSpeed(this.launchTicks);
		Vec3 moveVec;
		if (activeCore != null && targetCore != null) {
			Vec3 center = Vec3.atCenterOf(targetCore);
			Vec3 toCore = center.subtract(this.position());
			double dist = toCore.length();
			if (dist <= activeCore.activeTier().coreRadius() + 4.5) {
				ExoplanetRoute route = activeCore.selectedRoute();
				if (route != null) {
					OrbitalTransitManager.beginOutboundTransit(
						pilot, this, route, level.dimension().location(), targetCore
					);
					return;
				}
			}

			// First 14 ticks: lift off straight along parked heading; AFTER liftoff, carve a realistic banking curved arc into the Wormhole!
			float desiredYaw = computeYawFacingTarget(this.getX(), this.getZ(), center.x, center.z);
			float yawErr = Mth.wrapDegrees(desiredYaw - this.getYRot());
			float desiredRoll = 0.0f;
			if (this.launchTicks > 14) {
				float maxTurn = Mth.clamp(2.4f + Math.abs(yawErr) * 0.03f, 2.4f, 4.2f);
				float turnStep = Mth.clamp(yawErr, -maxTurn, maxTurn);
				this.setYRot(Mth.wrapDegrees(this.getYRot() + turnStep));
				desiredRoll = Mth.clamp(yawErr * 0.72f, -38.0f, 38.0f);
			}
			this.entityData.set(DATA_ROLL_DEG, Mth.lerp(0.18f, rollDeg(), desiredRoll));

			float curYawRad = (float) Math.toRadians(this.getYRot());
			double fwdX = -Math.sin(curYawRad);
			double fwdZ = Math.cos(curYawRad);
			float climbBlend = Mth.clamp((this.launchTicks - 6) / 18.0f, 0.0f, 1.0f);
			double targetDy = this.launchTicks <= 14
				? 0.22 * climbBlend
				: Mth.clamp((toCore.y / Math.max(dist, 0.1)) * climbBlend, -0.35, 0.78);
			double horizScale = Math.sqrt(Math.max(0.05, 1.0 - targetDy * targetDy));
			Vec3 dir = new Vec3(fwdX * horizScale, targetDy, fwdZ * horizScale).normalize();
			moveVec = dir.scale(speed);
			float pitch = (float) Math.toDegrees(Math.asin(Mth.clamp(dir.y, -0.45, 0.78)));
			this.entityData.set(DATA_PITCH_DEG, Mth.lerp(0.22f, pitchDeg(), pitch));
		} else {
			if (this.launchTicks > 30) {
				this.entityData.set(DATA_MODE, MODE_PARKED);
				this.entityData.set(DATA_THRUST, 0.0f);
				this.entityData.set(DATA_PITCH_DEG, 0.0f);
				this.setDeltaMovement(Vec3.ZERO);
				pilot.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_no_wormhole_ahead").withStyle(ChatFormatting.RED),
					false
				);
				return;
			}
			float yawRad = (float) Math.toRadians(this.getYRot());
			moveVec = new Vec3(-Math.sin(yawRad) * speed, 0.08, Math.cos(yawRad) * speed);
		}

		this.setPos(this.getX() + moveVec.x, this.getY() + moveVec.y, this.getZ() + moveVec.z);
		this.setDeltaMovement(moveVec);
	}

	/**
	 * True Aerodynamic Spaceplane Orbital Climb (45 seconds, 900 ticks):
	 * - Accelerates smoothly forward along nose yaw/pitch vector (x^1.5 speed, x^1.2 pitch curve)
	 * - Zero Y=320 ceiling clamp — climbs smoothly above Y=1000+ until the entire planet shrinks below!
	 */
	private void tickOrbitalAscent(ServerLevel level) {
		if (!(this.getFirstPassenger() instanceof ServerPlayer activePilot)) {
			// Pilot dismounted mid-ascent: safely engage auto-landing back to the nearest surface below!
			int groundY = Math.max(level.getMinBuildHeight() + 8,
				level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, this.blockPosition().getX(), this.blockPosition().getZ()));
			this.targetLandingX = this.getX();
			this.targetLandingZ = this.getZ();
			this.targetLandingY = groundY;
			this.entityData.set(DATA_MODE, MODE_AUTO_DESCENT);
			this.entityData.set(DATA_THRUST, 0.75f);
			return;
		}
		this.ascentTicks++;
		this.entityData.set(DATA_ASCENT_TICKS, this.ascentTicks);
		this.entityData.set(DATA_THRUST, 1.0f);
		this.entityData.set(DATA_LEG_DEPLOY, Math.max(0.0f, legDeploy() - 0.06f));
		this.entityData.set(DATA_ROLL_DEG, Mth.lerp(0.15f, rollDeg(), 0.0f));

		int desiredAscentBurn = Math.min(200, Math.round(200.0f * Mth.clamp(
			this.ascentTicks / (float) StarshipFlightPhysics.ASCENT_DURATION_TICKS, 0.0f, 1.0f)));
		if (desiredAscentBurn > this.ascentFuelBurned) {
			int stepBurn = Math.min(fuelUnits(), desiredAscentBurn - this.ascentFuelBurned);
			if (stepBurn > 0) {
				this.entityData.set(DATA_FUEL, fuelUnits() - stepBurn);
				this.ascentFuelBurned += stepBurn;
			}
		}

		StarshipFlightPhysics.AscentReading reading = StarshipFlightPhysics.computeAscentProfile(this.ascentTicks);
		float targetPitch = reading.pitchDeg();

		// Early terrain clearance safety: if rolling forward near a ridge during the first 8 seconds, smoothly pull pitch up!
		float yawRad = (float) Math.toRadians(this.getYRot());
		double fwdX = -Math.sin(yawRad);
		double fwdZ = Math.cos(yawRad);
		if (this.ascentTicks < 160) {
			int aheadX = Mth.floor(this.getX() + fwdX * 14.0);
			int aheadZ = Mth.floor(this.getZ() + fwdZ * 14.0);
			int ridgeY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, aheadX, aheadZ);
			if (ridgeY + 6.0 > this.getY()) {
				targetPitch = Math.max(targetPitch, 22.0f);
			}
		}

		float smoothPitch = Mth.lerp(0.24f, pitchDeg(), targetPitch);
		this.entityData.set(DATA_PITCH_DEG, smoothPitch);
		this.entityData.set(DATA_VECTOR_ANGLE, 0.0f);

		// Move STRICTLY along the spacecraft's 3D nose-forward vector!
		double pitchRad = Math.toRadians(smoothPitch);
		double speed = reading.forwardSpeed();
		double vx = fwdX * Math.cos(pitchRad) * speed;
		double vy = Math.sin(pitchRad) * speed;
		double vz = fwdZ * Math.cos(pitchRad) * speed;

		// Gentle ground clearance lift during very first ~1.5 seconds of forward speed build-up past 15 m/s
		if (this.ascentTicks < 35) {
			vy = Math.max(vy, 0.06);
		}

		this.setPos(this.getX() + vx, this.getY() + vy, this.getZ() + vz);
		this.setDeltaMovement(vx, vy, vz);
		this.entityData.set(DATA_GROUND_ALT, (float) Math.max(0.0, this.getY() - this.launchOriginY));

		if (this.ascentTicks == 200) {
			Component msg = Component.translatable("message.galacticpurpose.ship_ascent_stage2")
				.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
			forEachSeatedPlayer(member -> member.displayClientMessage(msg, false));
		} else if (this.ascentTicks == 610) {
			Component msg = Component.translatable("message.galacticpurpose.ship_ascent_stage3")
				.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
			forEachSeatedPlayer(member -> member.displayClientMessage(msg, false));
		}

		int targetAscentTicks = (this.interplanetaryTransfer || this.emergencyExoplanetReturn)
			? 380
			: StarshipFlightPhysics.ASCENT_DURATION_TICKS;
		if (this.ascentTicks >= targetAscentTicks) {
			if (this.getFirstPassenger() instanceof ServerPlayer pilot) {
				if (this.interplanetaryTransfer) {
					completeInterplanetaryMarsTransfer(level, pilot);
					return;
				}
				if (this.emergencyExoplanetReturn) {
					completeEmergencyExoplanetReturn(level, pilot);
					return;
				}
				ExoplanetRoute departed = ExoplanetRoute.fromDimensionId(level.dimension().location());
				if (departed != null) {
					OrbitalTransitManager.beginReturnTransit(pilot, this, departed);
				}
			}
		}
	}

	private void completeEmergencyExoplanetReturn(ServerLevel originLevel, ServerPlayer pilot) {
		net.minecraft.server.MinecraftServer server = originLevel.getServer();
		ServerLevel destLevel = com.galacticpurpose.compat.SpaceCompatManager.resolveMarsLevel(server);
		if (destLevel == null) {
			destLevel = server.overworld();
		}
		List<ServerPlayer> crew = collectSeatedCrew(pilot);
		CompoundTag cargo = exportCargoTag(server.registryAccess());
		int remainingFuel = Math.max(0, fuelUnits() - 300);
		long energy = this.energyStored;
		for (ServerPlayer member : crew) {
			member.stopRiding();
		}
		this.ejectPassengers();
		this.discard();

		BlockPos savedAnchor = com.galacticpurpose.ship.OrbitalTransitState.get(server)
			.getDimensionLaunchAnchor(destLevel.dimension().location());
		int prefX = savedAnchor != null ? savedAnchor.getX()
			: (destLevel.dimension().equals(Level.OVERWORLD) ? destLevel.getSharedSpawnPos().getX() : 0);
		int prefZ = savedAnchor != null ? savedAnchor.getZ()
			: (destLevel.dimension().equals(Level.OVERWORLD) ? destLevel.getSharedSpawnPos().getZ() : 0);
		StarshipLandingCalculator.LandingSite site =
			StarshipLandingCalculator.findDeconflictedLandingSite(destLevel, prefX, prefZ, true);
		double startY = Math.min(destLevel.getMaxBuildHeight() - 10, site.y() + 118.0);
		InterstellarShipEntity lander = InterstellarShipEntity.spawnForAutoDescent(
			destLevel, site.x() + 0.5, startY, site.z() + 0.5, site.y(), site.hydroPontoon(),
			remainingFuel, energy, cargo, server.registryAccess(), null, null
		);
		Component homeMsg = Component.translatable("message.galacticpurpose.orbital_returned_home")
			.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
		for (ServerPlayer member : crew) {
			member.setPortalCooldown(100);
			member.teleportTo(destLevel, site.x() + 0.5, startY, site.z() + 148.5, 180.0f, 14.0f);
			member.startRiding(lander, true);
			sendSoundEvent(member, ClientSoundEventPayload.EVENT_WORMHOLE_WARP, 0.72f, 1.0f);
			member.displayClientMessage(homeMsg, false);
		}
	}

	private void completeInterplanetaryMarsTransfer(ServerLevel originLevel, ServerPlayer pilot) {
		net.minecraft.server.MinecraftServer server = originLevel.getServer();
		boolean goingToMars = originLevel.dimension().equals(Level.OVERWORLD);
		ServerLevel destLevel = goingToMars
			? com.galacticpurpose.compat.SpaceCompatManager.resolveMarsLevel(server)
			: server.overworld();
		if (destLevel == null) {
			return;
		}
		com.galacticpurpose.ship.OrbitalTransitState transitState = com.galacticpurpose.ship.OrbitalTransitState.get(server);
		// Record exact launch position on origin planet so returning later lands right back where you took off!
		transitState.setDimensionLaunchAnchor(originLevel.dimension().location(), this.blockPosition());

		List<ServerPlayer> crew = collectSeatedCrew(pilot);
		CompoundTag cargo = exportCargoTag(server.registryAccess());
		int remainingFuel = Math.max(0, fuelUnits() - 200);
		long energy = this.energyStored;
		for (ServerPlayer member : crew) {
			member.stopRiding();
		}
		this.ejectPassengers();
		this.discard();

		BlockPos savedAnchor = transitState.getDimensionLaunchAnchor(destLevel.dimension().location());
		int prefX = savedAnchor != null ? savedAnchor.getX() : (goingToMars ? 0 : destLevel.getSharedSpawnPos().getX());
		int prefZ = savedAnchor != null ? savedAnchor.getZ() : (goingToMars ? 0 : destLevel.getSharedSpawnPos().getZ());
		StarshipLandingCalculator.LandingSite site =
			StarshipLandingCalculator.findDeconflictedLandingSite(destLevel, prefX, prefZ, true);
		double startY = Math.min(destLevel.getMaxBuildHeight() - 10, site.y() + 118.0);
		InterstellarShipEntity lander = InterstellarShipEntity.spawnForAutoDescent(
			destLevel, site.x() + 0.5, startY, site.z() + 0.5, site.y(), site.hydroPontoon(),
			remainingFuel, energy, cargo, server.registryAccess(), null, null
		);
		Component arrMsg = Component.translatable(goingToMars
			? "message.galacticpurpose.mars_arrived"
			: "message.galacticpurpose.orbital_returned_home"
		).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		for (ServerPlayer member : crew) {
			member.setPortalCooldown(100);
			member.teleportTo(destLevel, site.x() + 0.5, startY, site.z() + 148.5, 180.0f, 14.0f);
			member.startRiding(lander, true);
			sendSoundEvent(member, ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE, 0.72f, 0.96f);
			member.displayClientMessage(arrMsg, false);
		}
	}

	private static void keepCorridorChunksEntityTicking(ServerLevel level, double x, double z) {
		ChunkPos center = new ChunkPos(Mth.floor(x) >> 4, Mth.floor(z) >> 4);
		level.getChunkSource().addRegionTicket(RELOCATE_TICKET, center, 4, center);
		if (!level.areEntitiesLoaded(center.toLong())) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					ChunkPos adj = new ChunkPos(center.x + dx, center.z + dz);
					level.getChunkSource().addRegionTicket(RELOCATE_TICKET, adj, 4, adj);
					level.getChunk(adj.x, adj.z);
				}
			}
		}
	}

	private void consumeRelocateFuelProgress(int targetBurn) {
		int clamped = Math.min(this.relocateFuelTotal, targetBurn);
		if (clamped > this.relocateFuelBurned) {
			int step = Math.min(fuelUnits(), clamped - this.relocateFuelBurned);
			if (step > 0) {
				this.entityData.set(DATA_FUEL, fuelUnits() - step);
				this.relocateFuelBurned += step;
			}
		}
	}

	private void tickRelocating(ServerLevel level) {
		keepCorridorChunksEntityTicking(level, this.getX(), this.getZ());
		keepCorridorChunksEntityTicking(level, this.relocateTargetX, this.relocateTargetZ);
		this.relocateTicks++;

		if (this.relocateSubPhase == 0) {
			float yawRad = (float) Math.toRadians(this.getYRot());
			keepCorridorChunksEntityTicking(level, this.getX() - Math.sin(yawRad) * 24.0, this.getZ() + Math.cos(yawRad) * 24.0);
			keepCorridorChunksEntityTicking(level, this.getX() - Math.sin(yawRad) * 44.0, this.getZ() + Math.cos(yawRad) * 44.0);
			float spool = Mth.clamp(this.relocateTicks / 60.0f, 0.0f, 1.0f);
			this.entityData.set(DATA_THRUST, 0.22f + spool * 0.35f);
			this.entityData.set(DATA_LEG_DEPLOY, 1.0f);
			this.entityData.set(DATA_PITCH_DEG, 0.0f);
			this.entityData.set(DATA_ROLL_DEG, 0.0f);
			this.entityData.set(DATA_VECTOR_ANGLE, 0.0f);
			this.entityData.set(DATA_GROUND_ALT, 0.0f);
			this.setDeltaMovement(Vec3.ZERO);
			consumeRelocateFuelProgress(Math.round(this.relocateFuelTotal * 0.08f * spool));

			if (this.relocateTicks >= 60) {
				this.relocateSubPhase = 1;
				this.relocateTicks = 0;
				ServerPlayer notify = resolveRelocateNotifyPlayer(level);
				if (notify != null) {
					sendSoundEvent(notify, ClientSoundEventPayload.EVENT_IGNITION_GO, 0.72f, 1.02f);
				}
			}
			return;
		}

		double dx = this.relocateTargetX - this.getX();
		double dz = this.relocateTargetZ - this.getZ();
		double horizDist = Math.hypot(dx, dz);

		// First 14 ticks: takeoff roll & rotation straight along parked heading; AFTER lift-off, perform smooth GTA-5 banking turn along a natural curved arc!
		float rawErr = horizDist > 2.0
			? Mth.wrapDegrees(computeYawFacingTarget(this.getX(), this.getZ(), this.relocateTargetX, this.relocateTargetZ) - this.getYRot())
			: 0.0f;
		float desiredRoll = 0.0f;
		if (this.relocateTicks > 14 && horizDist > 2.5) {
			float steerErr = Math.abs(rawErr) > 158.0f
				? (float) (this.relocateTurnSign * Math.abs(rawErr))
				: rawErr;
			float maxTurn = Mth.clamp(2.2f + Math.abs(steerErr) * 0.025f, 2.2f, 3.8f);
			float deltaYaw = Mth.clamp(steerErr, -maxTurn, maxTurn);
			this.setYRot(Mth.wrapDegrees(this.getYRot() + deltaYaw));
			desiredRoll = Mth.clamp(steerErr * 0.90f, -42.0f, 42.0f);
		}
		this.entityData.set(DATA_ROLL_DEG, Mth.lerp(0.18f, rollDeg(), desiredRoll));

		float yawRad = (float) Math.toRadians(this.getYRot());
		double fwdX = -Math.sin(yawRad);
		double fwdZ = Math.cos(yawRad);
		keepCorridorChunksEntityTicking(level, this.getX() + fwdX * 24.0, this.getZ() + fwdZ * 24.0);

		double takeOffRoll = Mth.clamp(this.relocateTicks / 18.0, 0.0, 1.0);
		double cruiseMax = Mth.clamp(Math.max(horizDist, Math.abs(rawErr) * 0.28) * 0.034, 0.56, 1.45);
		this.relocateFwdSpeed = this.relocateTicks < 18
			? Math.max(0.24, 0.24 + (Math.min(0.85, cruiseMax) - 0.24) * Math.pow(takeOffRoll, 1.10))
			: Mth.lerp(0.14, this.relocateFwdSpeed, cruiseMax);

		double altNeeded = this.relocatePeakY - this.getY();
		float targetPitch;
		if (this.relocateTicks < 14) {
			targetPitch = 6.0f * (float) (takeOffRoll * takeOffRoll);
		} else if (altNeeded > 2.0) {
			targetPitch = Mth.clamp((float) (altNeeded * 1.40), 10.0f, 32.0f);
		} else {
			targetPitch = Mth.clamp((float) (altNeeded * 1.15), -6.0f, 8.0f);
		}
		float smoothPitch = Mth.lerp(0.20f, pitchDeg(), targetPitch);
		this.entityData.set(DATA_PITCH_DEG, smoothPitch);
		boolean aligned = Math.abs(rawErr) <= 34.0f;
		float preFlareVector = (aligned && horizDist < this.relocateBrakeDist + 6.0)
			? Mth.lerp(0.25f, syncedVectorAngle(), 78.0f)
			: Mth.lerp(0.20f, syncedVectorAngle(), 0.0f);
		this.entityData.set(DATA_VECTOR_ANGLE, preFlareVector);
		this.entityData.set(DATA_THRUST, 1.0f);
		this.entityData.set(DATA_LEG_DEPLOY, Math.max(0.0f, legDeploy() - 0.08f));

		double pitchRad = Math.toRadians(smoothPitch);
		double horizSpeed = Math.cos(pitchRad) * this.relocateFwdSpeed;
		this.relocateVertSpeed = Math.sin(pitchRad) * this.relocateFwdSpeed;
		if (this.relocateTicks >= 8 && this.relocateTicks < 24) {
			this.relocateVertSpeed = Math.max(this.relocateVertSpeed, 0.14);
		}
		double vx = fwdX * horizSpeed;
		double vz = fwdZ * horizSpeed;
		this.setPos(this.getX() + vx, this.getY() + this.relocateVertSpeed, this.getZ() + vz);
		this.setDeltaMovement(vx, this.relocateVertSpeed, vz);
		this.entityData.set(DATA_GROUND_ALT, (float) Math.max(0.0, this.getY() - this.targetLandingY));

		double remainingDx = this.relocateTargetX - this.getX();
		double remainingDz = this.relocateTargetZ - this.getZ();
		double remainingHoriz = Math.hypot(remainingDx, remainingDz);
		double forwardDot = remainingDx * fwdX + remainingDz * fwdZ;

		float flightFrac = 1.0f - Mth.clamp((float) (remainingHoriz / Math.max(1.0, this.relocateInitialDist)), 0.0f, 1.0f);
		consumeRelocateFuelProgress(Math.round(this.relocateFuelTotal * (0.08f + 0.72f * flightFrac)));

		if ((aligned && this.relocateTicks >= 20 && remainingHoriz <= this.relocateBrakeDist)
			|| (aligned && this.relocateTicks >= 16 && forwardDot <= 1.0)
			|| this.relocateTicks >= 220) {
			level.getChunk(Mth.floor(this.relocateTargetX) >> 4, Mth.floor(this.relocateTargetZ) >> 4);
			double norm = Math.max(0.01, remainingHoriz);
			this.landingDirX = norm > 0.05 ? (remainingDx / norm) : fwdX;
			this.landingDirZ = norm > 0.05 ? (remainingDz / norm) : fwdZ;
			this.landingFwdSpeed = Math.min(horizSpeed, Math.max(0.38, remainingHoriz * 0.055));
			this.landingVertSpeed = Math.min(-0.18, this.relocateVertSpeed * 0.45);
			if (syncedVectorAngle() < 78.0f) {
				this.entityData.set(DATA_VECTOR_ANGLE, 82.0f);
			}
			this.targetLandingX = this.relocateTargetX;
			this.targetLandingY = this.relocateTargetY;
			this.targetLandingZ = this.relocateTargetZ;
			this.hasLandingTarget = true;
			boolean waterTarget = !level.getFluidState(BlockPos.containing(this.relocateTargetX, this.relocateTargetY - 0.5, this.relocateTargetZ)).isEmpty();
			this.entityData.set(DATA_HYDRO_PONTOON, waterTarget);
			this.entityData.set(DATA_MODE, MODE_AUTO_DESCENT);
		}
	}

	private ServerPlayer resolveRelocateNotifyPlayer(ServerLevel level) {
		if (this.getFirstPassenger() instanceof ServerPlayer pilot) {
			return pilot;
		}
		if (this.relocateCommanderId != null) {
			return level.getServer().getPlayerList().getPlayer(this.relocateCommanderId);
		}
		return null;
	}

	private void tickAutoDescent(ServerLevel level) {
		keepCorridorChunksEntityTicking(level, this.getX(), this.getZ());
		double alt = Math.max(0.0, this.getY() - this.targetLandingY);
		this.entityData.set(DATA_GROUND_ALT, (float) alt);

		double tx = this.hasLandingTarget ? this.targetLandingX : this.getX();
		double tz = this.hasLandingTarget ? this.targetLandingZ : this.getZ();
		double dx = tx - this.getX();
		double dz = tz - this.getZ();
		double signedDist = dx * this.landingDirX + dz * this.landingDirZ;
		double horizDist = Math.hypot(dx, dz);

		StarshipFlightPhysics.DynamicLandingStep step = StarshipFlightPhysics.stepDynamicLanding(
			signedDist,
			this.landingFwdSpeed,
			this.landingVertSpeed,
			alt,
			pitchDeg(),
			syncedVectorAngle()
		);
		this.landingFwdSpeed = step.nextForwardSpeed();
		this.landingVertSpeed = step.nextVerticalSpeed();

		this.entityData.set(DATA_PITCH_DEG, step.pitchDeg());
		this.entityData.set(DATA_ROLL_DEG, Mth.lerp(0.18f, rollDeg(), 0.0f));
		this.entityData.set(DATA_VECTOR_ANGLE, step.vectorAngleDeg());
		this.entityData.set(DATA_THRUST, step.landingPhase() == 0 ? 0.42f : (step.landingPhase() == 1 ? 0.96f : 0.56f));
		this.entityData.set(
			DATA_LEG_DEPLOY,
			step.skidsExtended() ? Math.min(1.0f, legDeploy() + 0.09f) : Math.max(0.0f, legDeploy() - 0.05f)
		);
		if (this.relocateFuelTotal > 0) {
			float altDropFrac = 1.0f - Mth.clamp((float) (alt / 22.0), 0.0f, 1.0f);
			consumeRelocateFuelProgress(Math.round(this.relocateFuelTotal * (0.80f + 0.20f * altDropFrac)));
		}

		// Touchdown condition: skids kissed ground and horizontal PD damping settled over LZ
		if (alt <= 0.16 && horizDist <= 3.5 && Math.abs(this.landingFwdSpeed) <= 0.14) {
			if (this.relocateFuelTotal > 0) {
				consumeRelocateFuelProgress(this.relocateFuelTotal);
				this.relocateFuelTotal = 0;
				this.relocateFuelBurned = 0;
			}
			this.setPos(tx, this.targetLandingY, tz);
			this.setDeltaMovement(Vec3.ZERO);
			this.hasLandingTarget = false;
			this.landingFwdSpeed = 0.0;
			this.landingVertSpeed = 0.0;
			this.entityData.set(DATA_MODE, MODE_PARKED);
			this.entityData.set(DATA_LEG_DEPLOY, 1.0f);
			this.entityData.set(DATA_THRUST, 0.0f);
			this.entityData.set(DATA_PITCH_DEG, 0.0f);
			this.entityData.set(DATA_ROLL_DEG, 0.0f);
			this.entityData.set(DATA_VECTOR_ANGLE, 0.0f);
			this.entityData.set(DATA_GROUND_ALT, 0.0f);
			if (!this.getPassengers().isEmpty()) {
				ExoplanetRoute planet = ExoplanetRoute.fromDimensionId(level.dimension().location());
				Component touchMsg;
				if (planet != null) {
					int dist = (int) Math.round(Math.hypot(
						ExoplanetLandmarkBuilder.LANDMARK_X - this.getX(),
						ExoplanetLandmarkBuilder.LANDMARK_Z - this.getZ()
					));
					String dir = StarshipFlightPhysics.computeCompassBearing(
						ExoplanetLandmarkBuilder.LANDMARK_X - this.getX(),
						ExoplanetLandmarkBuilder.LANDMARK_Z - this.getZ()
					);
					touchMsg = Component.translatable(
						"message.galacticpurpose.ship_touchdown_exoplanet",
						Component.translatable(planet.landmarkNameKey()),
						dist, dir
					).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
				} else {
					touchMsg = Component.translatable("message.galacticpurpose.ship_touchdown")
						.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
				}
				forEachSeatedPlayer(member -> {
					sendSoundEvent(member, ClientSoundEventPayload.EVENT_HYDRAULIC_TOUCHDOWN, 0.72f, 1.0f);
					member.displayClientMessage(touchMsg, false);
				});
			}
			if (this.relocateCommanderId != null) {
				ServerPlayer commander = level.getServer().getPlayerList().getPlayer(this.relocateCommanderId);
				this.relocateCommanderId = null;
				if (commander != null && commander != this.getFirstPassenger()) {
					sendSoundEvent(commander, ClientSoundEventPayload.EVENT_HYDRAULIC_TOUCHDOWN, 0.72f, 1.0f);
					commander.displayClientMessage(
						Component.translatable(
							"message.galacticpurpose.ship_relocate_arrived",
							Mth.floor(tx), Mth.floor(this.targetLandingY), Mth.floor(tz)
						).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
						false
					);
				}
			}
			return;
		}

		// Smoothly align yaw toward target landing clearing if approaching off-axis during manual Auto-Land
		if (horizDist > 4.5) {
			float desiredYaw = computeYawFacingTarget(this.getX(), this.getZ(), tx, tz);
			float yawErr = Mth.wrapDegrees(desiredYaw - this.getYRot());
			this.setYRot(Mth.wrapDegrees(this.getYRot() + Mth.clamp(yawErr, -3.5f, 3.5f)));
		}

		// Apply true forward-axis speed plus subtle lateral cross-track centering without flipping heading yaw
		double latX = dx - signedDist * this.landingDirX;
		double latZ = dz - signedDist * this.landingDirZ;
		double vx = this.landingDirX * this.landingFwdSpeed + Mth.clamp(latX * 0.15, -0.25, 0.25);
		double vz = this.landingDirZ * this.landingFwdSpeed + Mth.clamp(latZ * 0.15, -0.25, 0.25);
		double vy = this.landingVertSpeed;

		double nextY = Math.max(this.targetLandingY, this.getY() + vy);
		this.setPos(this.getX() + vx, nextY, this.getZ() + vz);
		this.setDeltaMovement(vx, vy, vz);
	}

	private static void sendSoundEvent(ServerPlayer player, int eventId, float volume, float pitch) {
		ServerPlayNetworking.send(player, new ClientSoundEventPayload(eventId, volume, pitch));
	}

	@Override
	public Vec3 getPassengerRidingPosition(Entity passenger) {
		// Rotate up to 4 cockpit/crew seats strictly WITH the 1.9x Horizon Lander's yaw, pitch & roll so crew NEVER poke through the hull!
		double scale = 1.90;
		double pivotY = 1.25 * scale;
		int seatIndex = Math.max(0, this.getPassengers().indexOf(passenger));
		double localX;
		double localY;
		double localZ;
		switch (seatIndex) {
			case 0 -> {
				localX = 0.0;
				localY = 1.32 * scale - pivotY;
				localZ = 1.85 * scale;
			}
			case 1 -> {
				localX = -0.64 * scale;
				localY = 1.28 * scale - pivotY;
				localZ = 0.92 * scale;
			}
			case 2 -> {
				localX = 0.64 * scale;
				localY = 1.28 * scale - pivotY;
				localZ = 0.92 * scale;
			}
			default -> {
				localX = 0.0;
				localY = 1.28 * scale - pivotY;
				localZ = 0.12 * scale;
			}
		}
		var basis = com.galacticpurpose.ship.StarshipManualFlightPhysics.computeBasis(this.getYRot(), pitchDeg(), rollDeg());
		var worldOff = basis.localToWorld(localX, localY, localZ);
		return new Vec3(this.getX() + worldOff.x(), this.getY() + pivotY + worldOff.y(), this.getZ() + worldOff.z());
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	public boolean canBeCollidedWith() {
		return true;
	}

	@Override
	public boolean isPickable() {
		return !this.isRemoved();
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (this.isInvulnerableTo(source) || this.level().isClientSide) {
			return false;
		}
		if (source.getEntity() instanceof ServerPlayer sp && sp.isShiftKeyDown()) {
			if (sp.isCreative()) {
				this.discard();
				return true;
			}
			return deconstructShip(sp);
		}
		if (source.is(DamageTypeTags.IS_EXPLOSION) && shipMode() == MODE_PARKED) {
			Vec3 src = source.getSourcePosition();
			Vec3 away = src != null ? this.position().subtract(src) : new Vec3(0.0, 1.0, 0.0);
			Vec3 dir = new Vec3(away.x, Math.max(1.2, Math.abs(away.y) + 1.4), away.z).normalize();
			double power = Mth.clamp(amount * 0.08, 0.35, 1.45);
			applyBlastImpulse(
				dir.scale(power),
				(float) ((this.level().random.nextFloat() - 0.4f) * 18.0f),
				(float) ((this.level().random.nextFloat() - 0.5f) * 24.0f)
			);
			return true;
		}
		return false;
	}

	/**
	 * Physically deconstructs a parked Horizon Lander into its 27-slot cargo + salvaged engineering modules
	 * (replacing unrealistic pocket-blueprint folding in Survival; relocate via Manual Flight or Flight Director!).
	 */
	public boolean deconstructShip(ServerPlayer player) {
		if (this.level().isClientSide || shipMode() != MODE_PARKED) {
			if (player != null) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_pack_only_parked").withStyle(ChatFormatting.YELLOW),
					false
				);
			}
			return false;
		}
		this.ejectPassengers();
		net.minecraft.world.Containers.dropContents(this.level(), this.blockPosition(), this.inventory);
		this.spawnAtLocation(new ItemStack(com.galacticpurpose.registry.ModBlocks.STARSHIP_HULL_PLATING, 6));
		this.spawnAtLocation(new ItemStack(com.galacticpurpose.registry.ModBlocks.STARSHIP_THRUSTER_BLOCK, 3));
		this.spawnAtLocation(new ItemStack(com.galacticpurpose.registry.ModBlocks.REINFORCED_VIEWPORT_GLASS, 2));
		this.spawnAtLocation(new ItemStack(com.galacticpurpose.registry.ModBlocks.STARSHIP_HELM, 1));
		this.spawnAtLocation(new ItemStack(com.galacticpurpose.registry.ModBlocks.STARSHIP_CARGO_LOCKER, 1));
		this.spawnAtLocation(new ItemStack(com.galacticpurpose.registry.ModBlocks.SOLAR_TELEMETRY_MONITOR, 1));
		this.spawnAtLocation(new ItemStack(com.galacticpurpose.registry.ModBlocks.SUIT_CHARGER, 1));
		if (player != null) {
			player.closeContainer();
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.ship_deconstructed").withStyle(ChatFormatting.GOLD),
				false
			);
		}
		this.level().playSound(null, this.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.4f, 0.65f);
		this.discard();
		return true;
	}

	/**
	 * Packs a parked lander cleanly back into a Survival-portable Starship Blueprint item,
	 * dropping cargo contents safely and preserving remaining fuel and flux charge in NBT.
	 */
	public boolean packUpIntoItem(ServerPlayer player) {
		if (this.level().isClientSide || shipMode() != MODE_PARKED) {
			if (player != null) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.ship_pack_only_parked").withStyle(ChatFormatting.YELLOW),
					false
				);
			}
			return false;
		}
		this.ejectPassengers();
		net.minecraft.world.Containers.dropContents(this.level(), this.blockPosition(), this.inventory);
		ItemStack packedBlueprint = new ItemStack(com.galacticpurpose.registry.ModItems.STARSHIP_BLUEPRINT);
		com.galacticpurpose.item.StarshipBlueprintItem.writePackedState(
			packedBlueprint, fuelUnits(), this.energyStored, this.originDimId, this.originCorePos
		);
		if (player != null) {
			player.closeContainer();
			player.getInventory().placeItemBackInInventory(packedBlueprint);
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.ship_packed", fuelUnits()).withStyle(ChatFormatting.AQUA),
				false
			);
		} else {
			this.spawnAtLocation(packedBlueprint);
		}
		this.level().playSound(null, this.blockPosition(), net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, 1.4f, 0.72f);
		this.discard();
		return true;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 480.0 * 480.0;
	}

	public CompoundTag exportCargoTag(HolderLookup.Provider registries) {
		NonNullList<ItemStack> cargo = NonNullList.withSize(27, ItemStack.EMPTY);
		for (int i = 0; i < 27; i++) {
			cargo.set(i, this.inventory.getItem(i).copy());
		}
		CompoundTag tag = new CompoundTag();
		ContainerHelper.saveAllItems(tag, cargo, registries);
		return tag;
	}

	public void importCargoTag(CompoundTag tag, HolderLookup.Provider registries) {
		NonNullList<ItemStack> cargo = NonNullList.withSize(27, ItemStack.EMPTY);
		if (tag != null && !tag.isEmpty()) {
			ContainerHelper.loadAllItems(tag, cargo, registries);
		}
		for (int i = 0; i < 27; i++) {
			this.inventory.setItem(i, cargo.get(i));
		}
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		this.entityData.set(DATA_MODE, tag.getInt("ShipMode"));
		this.entityData.set(DATA_FUEL, tag.getInt("Fuel"));
		this.energyStored = tag.getLong("Energy");
		this.entityData.set(DATA_ENERGY_K, (int) (this.energyStored / 1000L));
		this.entityData.set(DATA_LEG_DEPLOY, tag.getFloat("LegDeploy"));
		this.entityData.set(DATA_HYDRO_PONTOON, tag.getBoolean("HydroPontoon"));
		this.entityData.set(DATA_PITCH_DEG, tag.getFloat("PitchDeg"));
		this.entityData.set(DATA_ROLL_DEG, tag.getFloat("RollDeg"));
		this.entityData.set(DATA_VECTOR_ANGLE, tag.getFloat("VectorAngle"));
		this.entityData.set(DATA_HULL_INTEGRITY, tag.contains("HullIntegrity") ? Mth.clamp(tag.getFloat("HullIntegrity"), 0.0f, MAX_HULL_INTEGRITY) : MAX_HULL_INTEGRITY);
		this.entityData.set(DATA_THROTTLE, Mth.clamp(tag.getFloat("Throttle"), 0.0f, 1.0f));
		this.manualVtolMode = !tag.contains("ManualVtol") || tag.getBoolean("ManualVtol");
		this.manualGearDown = !tag.contains("ManualGear") || tag.getBoolean("ManualGear");
		updateFlightFlags(false, false, false);
		this.relocateFuelTotal = tag.getInt("RelocateFuelTotal");
		this.relocateFuelBurned = tag.getInt("RelocateFuelBurned");
		this.relocateInitialDist = tag.contains("RelocateInitDist") ? tag.getDouble("RelocateInitDist") : 1.0;
		this.relocateTurnSign = tag.contains("RelocateTurnSign") ? tag.getInt("RelocateTurnSign") : 1;
		this.ascentFuelBurned = tag.getInt("AscentFuelBurned");
		this.extVelX = tag.getDouble("ExtVelX");
		this.extVelY = tag.getDouble("ExtVelY");
		this.extVelZ = tag.getDouble("ExtVelZ");
		this.targetLandingY = tag.getDouble("TargetLandingY");
		this.targetLandingX = tag.getDouble("TargetLandingX");
		this.targetLandingZ = tag.getDouble("TargetLandingZ");
		this.hasLandingTarget = tag.getBoolean("HasLandingTarget");
		this.launchOriginY = tag.getDouble("LaunchOriginY");
		this.countdownTicks = tag.getInt("CountdownTicks");
		this.launchTicks = tag.getInt("LaunchTicks");
		this.ascentTicks = tag.getInt("AscentTicks");
		this.countdownForExoplanet = tag.getBoolean("CountdownForExoplanet");
		this.relocateTargetX = tag.getDouble("RelocateTargetX");
		this.relocateTargetY = tag.getDouble("RelocateTargetY");
		this.relocateTargetZ = tag.getDouble("RelocateTargetZ");
		this.relocatePeakY = tag.getDouble("RelocatePeakY");
		this.relocateBrakeDist = tag.getDouble("RelocateBrakeDist");
		this.relocateFwdSpeed = tag.getDouble("RelocateFwdSpeed");
		this.relocateVertSpeed = tag.getDouble("RelocateVertSpeed");
		this.relocateSubPhase = tag.getInt("RelocateSubPhase");
		this.relocateTicks = tag.getInt("RelocateTicks");
		this.relocateCommanderId = tag.hasUUID("RelocateCommander") ? tag.getUUID("RelocateCommander") : null;
		this.entityData.set(DATA_COUNTDOWN_TICKS, this.countdownTicks);
		this.entityData.set(DATA_ASCENT_TICKS, this.ascentTicks);
		if (tag.contains("OriginDim")) {
			this.originDimId = ResourceLocation.tryParse(tag.getString("OriginDim"));
		}
		if (tag.contains("OriginX")) {
			this.originCorePos = new BlockPos(tag.getInt("OriginX"), tag.getInt("OriginY"), tag.getInt("OriginZ"));
		}
		if (tag.contains("LockedCoreX")) {
			this.lockedWormholeCorePos = new BlockPos(tag.getInt("LockedCoreX"), tag.getInt("LockedCoreY"), tag.getInt("LockedCoreZ"));
		}
		importCargoTag(tag.getCompound("Cargo"), this.registryAccess());
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		tag.putInt("ShipMode", shipMode());
		tag.putInt("Fuel", fuelUnits());
		tag.putLong("Energy", this.energyStored);
		tag.putFloat("LegDeploy", legDeploy());
		tag.putBoolean("HydroPontoon", hydroPontoon());
		tag.putFloat("PitchDeg", pitchDeg());
		tag.putFloat("RollDeg", rollDeg());
		tag.putFloat("VectorAngle", syncedVectorAngle());
		tag.putFloat("HullIntegrity", hullIntegrity());
		tag.putFloat("Throttle", throttle());
		tag.putBoolean("ManualVtol", this.manualVtolMode);
		tag.putBoolean("ManualGear", this.manualGearDown);
		tag.putInt("RelocateFuelTotal", this.relocateFuelTotal);
		tag.putInt("RelocateFuelBurned", this.relocateFuelBurned);
		tag.putDouble("RelocateInitDist", this.relocateInitialDist);
		tag.putInt("RelocateTurnSign", this.relocateTurnSign);
		tag.putInt("AscentFuelBurned", this.ascentFuelBurned);
		tag.putDouble("ExtVelX", this.extVelX);
		tag.putDouble("ExtVelY", this.extVelY);
		tag.putDouble("ExtVelZ", this.extVelZ);
		tag.putDouble("TargetLandingY", this.targetLandingY);
		tag.putDouble("TargetLandingX", this.targetLandingX);
		tag.putDouble("TargetLandingZ", this.targetLandingZ);
		tag.putBoolean("HasLandingTarget", this.hasLandingTarget);
		tag.putDouble("LaunchOriginY", this.launchOriginY);
		tag.putInt("CountdownTicks", this.countdownTicks);
		tag.putInt("LaunchTicks", this.launchTicks);
		tag.putInt("AscentTicks", this.ascentTicks);
		tag.putBoolean("CountdownForExoplanet", this.countdownForExoplanet);
		tag.putDouble("RelocateTargetX", this.relocateTargetX);
		tag.putDouble("RelocateTargetY", this.relocateTargetY);
		tag.putDouble("RelocateTargetZ", this.relocateTargetZ);
		tag.putDouble("RelocatePeakY", this.relocatePeakY);
		tag.putDouble("RelocateBrakeDist", this.relocateBrakeDist);
		tag.putDouble("RelocateFwdSpeed", this.relocateFwdSpeed);
		tag.putDouble("RelocateVertSpeed", this.relocateVertSpeed);
		tag.putInt("RelocateSubPhase", this.relocateSubPhase);
		tag.putInt("RelocateTicks", this.relocateTicks);
		if (this.relocateCommanderId != null) {
			tag.putUUID("RelocateCommander", this.relocateCommanderId);
		}
		if (this.originDimId != null) {
			tag.putString("OriginDim", this.originDimId.toString());
		}
		if (this.originCorePos != null) {
			tag.putInt("OriginX", this.originCorePos.getX());
			tag.putInt("OriginY", this.originCorePos.getY());
			tag.putInt("OriginZ", this.originCorePos.getZ());
		}
		if (this.lockedWormholeCorePos != null) {
			tag.putInt("LockedCoreX", this.lockedWormholeCorePos.getX());
			tag.putInt("LockedCoreY", this.lockedWormholeCorePos.getY());
			tag.putInt("LockedCoreZ", this.lockedWormholeCorePos.getZ());
		}
		tag.put("Cargo", exportCargoTag(this.registryAccess()));
	}

	@Override
	public Integer getScreenOpeningData(ServerPlayer player) {
		return this.getId();
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("entity.galacticpurpose.interstellar_ship");
	}

	@Override
	public AbstractContainerMenu createMenu(int syncId, Inventory playerInv, Player player) {
		return new StarshipMenu(syncId, playerInv, this);
	}
}
