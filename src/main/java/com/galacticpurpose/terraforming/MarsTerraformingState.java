package com.galacticpurpose.terraforming;

import com.galacticpurpose.compat.SpaceCompatManager;
import com.galacticpurpose.config.ModConfig;
import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.item.LeadArmorItem;
import com.galacticpurpose.item.SuitEnergyHelper;
import com.galacticpurpose.network.MarsStageTransitionPayload;
import com.galacticpurpose.network.MarsSyncPayload;
import com.galacticpurpose.registry.ModDamageTypes;
import com.galacticpurpose.stellar.StellarEngineeringState;
import com.galacticpurpose.stellar.StellarStage;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persistent Mars dimension state storing Heat, Pressure, Oxygen, Red Giant phase, and Solar Storm cycle.
 */
public final class MarsTerraformingState extends SavedData {
	private static final String DATA_NAME = "galacticpurpose_mars_terraforming";
	private static final String TAG_HEAT = "HeatPoints";
	private static final String TAG_PRESSURE = "PressurePoints";
	private static final String TAG_OXYGEN = "OxygenPoints";
	private static final String TAG_RED_GIANT = "RedGiantActive";
	private static final String TAG_RED_GIANT_TRIGGERED = "RedGiantTriggered";
	private static final String TAG_STORM_TICKS = "StormCycleTicks";
	private static final String TAG_STORM_ANNOUNCED = "StormAnnouncedPhase";
	private static final String TAG_ANNOUNCED_WATER = "AnnouncedWater";
	private static final String TAG_ANNOUNCED_FLORA = "AnnouncedFlora";
	private static final String TAG_ANNOUNCED_BREATHABLE = "AnnouncedBreathable";
	private static final String TAG_MAGNETOSPHERE_MASK = "MagnetosphereMask";
	private static final String TAG_PLANETARY_STAGE = "PlanetaryStage";
	private static final String TAG_HABITABLE_GRACE_TICKS = "HabitableGraceTicks";
	private static final int RED_GIANT_HABITABLE_GRACE_TICKS = 600; // 30 calm seconds of green Mars before Red Giant arrives!
	public static final double LOCAL_MAGNETO_DOME_RADIUS = 96.0;

	private static final ResourceLocation GC_FALLING_METEOR =
		ResourceLocation.fromNamespaceAndPath("galacticraft", "falling_meteor");

	private static final Map<UUID, Double> LAST_STORM_LEAKAGE = new ConcurrentHashMap<>();
	private static final Map<UUID, BlockPos> LAST_SAFE_MARS_POS = new ConcurrentHashMap<>();
	private static final Set<UUID> DIED_OFF_EARTH_NO_BED = ConcurrentHashMap.newKeySet();

	public static final Factory<MarsTerraformingState> FACTORY = new Factory<>(
		MarsTerraformingState::new,
		MarsTerraformingState::load,
		null
	);

	private double heatPoints = 0.0;
	private double pressurePoints = 0.0;
	private double oxygenPoints = 0.0;
	private boolean redGiantActive = false;
	private boolean redGiantTriggeredOnce = false;
	private long stormCycleTicks = 0L;
	private SolarStormPhase lastAnnouncedStormPhase = SolarStormPhase.DORMANT;
	private long lastSyncGameTime = -100L;
	private boolean lastBreathableSent = false;
	private boolean announcedWater = false;
	private boolean announcedFlora = false;
	private boolean announcedBreathable = false;
	private int magnetosphereMask = 0;
	private int planetaryStage = 0;
	private int habitableGraceTicks = 0;
	private final Map<Long, Integer> chunkAppliedStage = new ConcurrentHashMap<>();
	private final Queue<ChunkPos> pendingStageTransformChunks = new ArrayDeque<>();
	private final Set<Long> queuedTransformKeys = new HashSet<>();
	private final Map<BlockPos, Long> activeLocalShields = new ConcurrentHashMap<>();
	private boolean marsMonolithChecked = false;

	public static void registerEvents() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
			syncPlayer(handler.getPlayer()));
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity instanceof ServerPlayer sp)) {
				return;
			}
			ServerLevel lvl = sp.serverLevel();
			boolean offEarth = SpaceCompatManager.get().isMars(lvl)
				|| com.galacticpurpose.wormhole.ExoplanetRoute.fromDimensionId(lvl.dimension().location()) != null;
			if (!offEarth || sp.getRespawnPosition() != null) {
				return;
			}
			ServerLevel ow = lvl.getServer().overworld();
			var stState = StellarEngineeringState.get(lvl.getServer());
			var phase = com.galacticpurpose.climate.SolarInstabilityCalculator.evaluate(
				ow.getDayTime() / 24000L, ow.getDayTime() % 24000L, true, false, false,
				ModConfig.get(), stState.stage(), stState.earthRestorationProgress()
			).phase();
			if (phase == com.galacticpurpose.climate.CollapsePhase.CRITICAL
				|| phase == com.galacticpurpose.climate.CollapsePhase.TERMINAL) {
				DIED_OFF_EARTH_NO_BED.add(sp.getUUID());
			}
		});
		net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (alive || !DIED_OFF_EARTH_NO_BED.remove(newPlayer.getUUID())) {
				return;
			}
			ServerLevel mars = SpaceCompatManager.resolveMarsLevel(newPlayer.getServer());
			if (mars == null) {
				return;
			}
			BlockPos saved = LAST_SAFE_MARS_POS.get(newPlayer.getUUID());
			int tx = saved != null ? saved.getX() : 0;
			int tz = saved != null ? saved.getZ() : 0;
			mars.getChunk(tx >> 4, tz >> 4);
			int ty = Math.max(mars.getMinBuildHeight() + 10,
				mars.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz));
			newPlayer.teleportTo(mars, tx + 0.5, ty + 0.5, tz + 0.5, newPlayer.getYRot(), 0.0f);
			newPlayer.addEffect(new net.minecraft.world.effect.MobEffectInstance(
				net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 120, 2
			));
			newPlayer.displayClientMessage(
				Component.translatable("message.galacticpurpose.mars_emergency_respawn")
					.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				false
			);
			syncPlayer(newPlayer);
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
			syncPlayer(player);
			if (SpaceCompatManager.get().isMars(destination)) {
				MarsTerraformingState st = get(destination);
				if (!st.marsMonolithChecked) {
					st.marsMonolithChecked = true;
					com.galacticpurpose.exoplanet.ExoplanetLandmarkBuilder.ensureMarsMonolithBuilt(destination);
				}
			}
		});
		ServerChunkEvents.CHUNK_LOAD.register((serverLevel, chunk) -> {
			if (!SpaceCompatManager.get().isMars(serverLevel)) {
				return;
			}
			MarsTerraformingState st = get(serverLevel);
			if (st.planetaryStage > 0) {
				long key = chunk.getPos().toLong();
				int applied = st.chunkAppliedStage.getOrDefault(key, 0);
				if (applied < st.planetaryStage) {
					MarsWorldTerraformer.transformChunkToStage(serverLevel, chunk, st.planetaryStage, false);
					if (st.chunkAppliedStage.size() > 16_384) {
						st.chunkAppliedStage.clear();
					}
					st.chunkAppliedStage.put(key, st.planetaryStage);
				}
			}
		});
		ServerTickEvents.END_WORLD_TICK.register(MarsTerraformingState::onMarsWorldTick);
		ServerEntityEvents.ENTITY_LOAD.register((entity, serverLevel) -> {
			if (!SpaceCompatManager.get().isMars(serverLevel)) {
				return;
			}
			if (BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).equals(GC_FALLING_METEOR)) {
				if (get(serverLevel).snapshot().meteorCalm()) {
					entity.discard();
				}
			}
		});
	}

	private static void onMarsWorldTick(ServerLevel level) {
		if (!SpaceCompatManager.get().isMars(level)) {
			return;
		}
		MarsTerraformingState state = get(level);
		MarsProgressSnapshot snap = state.snapshot();

		// 1. Update Galacticraft breathability & trigger cinematic planetary stage fades + chunk-wide transformation!
		int computedStage = MarsWorldTerraformer.stageForSnapshot(snap);
		if (computedStage > state.planetaryStage) {
			state.planetaryStage = computedStage;
			state.setDirty();
			String titleKey = switch (computedStage) {
				case 1 -> "hud.galacticpurpose.mars_fade_water_title";
				case 2 -> "hud.galacticpurpose.mars_fade_flora_title";
				default -> "hud.galacticpurpose.mars_fade_habitable_title";
			};
			String subKey = switch (computedStage) {
				case 1 -> "hud.galacticpurpose.mars_fade_water_sub";
				case 2 -> "hud.galacticpurpose.mars_fade_flora_sub";
				default -> "hud.galacticpurpose.mars_fade_habitable_sub";
			};
			MarsStageTransitionPayload fadePayload = new MarsStageTransitionPayload(computedStage, titleKey, subKey);
			int viewDist = level.getServer() != null ? level.getServer().getPlayerList().getViewDistance() : 12;
			int radius = Math.max(10, Math.min(18, viewDist + 2));
			for (ServerPlayer sp : level.players()) {
				ServerPlayNetworking.send(sp, fadePayload);
				int pcx = sp.chunkPosition().x;
				int pcz = sp.chunkPosition().z;
				// Spiral outward ring-by-ring across the ENTIRE render distance so NO chunk walls ever appear!
				for (int r = 0; r <= radius; r++) {
					for (int dx = -r; dx <= r; dx++) {
						for (int dz = -r; dz <= r; dz++) {
							if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
								continue;
							}
							int cx = pcx + dx;
							int cz = pcz + dz;
							if (!level.hasChunk(cx, cz)) {
								continue;
							}
							long key = ChunkPos.asLong(cx, cz);
							if (state.queuedTransformKeys.add(key)) {
								state.pendingStageTransformChunks.add(new ChunkPos(cx, cz));
							}
						}
					}
				}
			}
		}

		// Rolling sweep every 8 ticks across EVERY Mars player's view distance: guarantees ZERO red strips
		// or untransformed chunk borders even when flying fast across previously loaded chunks!
		if (state.planetaryStage > 0 && level.getGameTime() % 8L == 0L && !level.players().isEmpty()) {
			int viewDist = level.getServer() != null ? level.getServer().getPlayerList().getViewDistance() : 12;
			int sweepRadius = Math.max(10, Math.min(18, viewDist + 2));
			for (ServerPlayer sp : level.players()) {
				if (sp.onGround() && sp.isAlive()) {
					LAST_SAFE_MARS_POS.put(sp.getUUID(), sp.blockPosition());
				}
				int pcx = sp.chunkPosition().x;
				int pcz = sp.chunkPosition().z;
				for (int dx = -sweepRadius; dx <= sweepRadius; dx++) {
					for (int dz = -sweepRadius; dz <= sweepRadius; dz++) {
						int cx = pcx + dx;
						int cz = pcz + dz;
						long key = ChunkPos.asLong(cx, cz);
						if (state.chunkAppliedStage.getOrDefault(key, 0) >= state.planetaryStage) {
							continue;
						}
						if (!level.hasChunk(cx, cz)) {
							continue;
						}
						if (state.queuedTransformKeys.add(key)) {
							state.pendingStageTransformChunks.add(new ChunkPos(cx, cz));
						}
					}
				}
			}
		}

		// Process up to 18 direct-section chunks per tick (~4ms/tick) so the ENTIRE view distance completes
		// seamlessly behind the cinematic fade curtain with zero FPS drop and zero OOM!
		for (int i = 0; i < 18 && !state.pendingStageTransformChunks.isEmpty(); i++) {
			ChunkPos cp = state.pendingStageTransformChunks.poll();
			if (cp == null) {
				continue;
			}
			long key = cp.toLong();
			state.queuedTransformKeys.remove(key);
			if (!level.hasChunk(cp.x, cp.z)) {
				continue;
			}
			if (state.chunkAppliedStage.getOrDefault(key, 0) >= state.planetaryStage) {
				continue;
			}
			LevelChunk chunk = level.getChunk(cp.x, cp.z);
			MarsWorldTerraformer.transformChunkToStage(level, chunk, state.planetaryStage, true);
			if (state.chunkAppliedStage.size() > 16_384) {
				state.chunkAppliedStage.clear();
			}
			state.chunkAppliedStage.put(key, state.planetaryStage);
		}

		// Prune expired local magnetosphere dome beacons (powered spires heartbeat every second)
		if (level.getGameTime() % 40L == 0L && !state.activeLocalShields.isEmpty()) {
			long now = level.getGameTime();
			state.activeLocalShields.entrySet().removeIf(e -> now - e.getValue() > 80L);
		}

		if (snap.liquidWaterReady() && !state.announcedWater) {
			state.announcedWater = true;
			state.setDirty();
			broadcastToDimension(level, Component.translatable("message.galacticpurpose.mars_milestone_water")
				.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
		}
		if (snap.floraReady() && !state.announcedFlora) {
			state.announcedFlora = true;
			state.setDirty();
			broadcastToDimension(level, Component.translatable("message.galacticpurpose.mars_milestone_flora")
				.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
		}
		if (snap.breathable() && !state.announcedBreathable) {
			state.announcedBreathable = true;
			state.setDirty();
			broadcastToDimension(level, Component.translatable("message.galacticpurpose.mars_milestone_breathable")
				.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
			for (ServerPlayer sp : level.players()) {
				com.galacticpurpose.progression.PlayerProgressionState.grant(
					sp, com.galacticpurpose.progression.MissionProgress.BIT_MARS_TERRAFORMED
				);
			}
		}
		if (snap.breathable() != state.lastBreathableSent) {
			state.lastBreathableSent = snap.breathable();
			SpaceCompatManager.get().setMarsBreathable(level, snap.breathable());
		}

		// 2. Standalone Martian 0.38g gravity & thin-atmosphere oxygen check (planet terrain now evolves cleanly per stage!)
		if (level.getGameTime() % 20L == 0L && level.dimension().equals(SpaceCompatManager.BUILTIN_MARS_KEY)) {
			tickBuiltinMarsEnvironment(level, snap);
		}

		// 3. Dying Sun replacement clears Red Giant CME permanently!
		StellarStage stellarStage = level.getServer() != null
			? StellarEngineeringState.get(level.getServer()).stage()
			: StellarStage.DYING_RED_GIANT;
		boolean dyingSunGone = stellarStage == StellarStage.SOLAR_VOIDED_DARKNESS || stellarStage.hasNewStar();
		if (dyingSunGone) {
			if (state.redGiantActive) {
				state.activateRedGiant(level, false);
				broadcastToDimension(level, Component.translatable("message.galacticpurpose.mars_red_giant_cleared")
					.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
			}
			if (level.getGameTime() % 40L == 0L) {
				state.syncDimensionIfThrottled(level);
			}
			return;
		}

		// 4. Red Giant triggers after Mars is 100% terraformed + calm habitable grace (30s, or 3s if Overworld is already TERMINAL)
		boolean marsFullyTerraformed = snap.breathable() && snap.heatPercent() >= 95.0f && snap.pressurePercent() >= 95.0f;
		if (!state.redGiantTriggeredOnce && ModConfig.get().enableRedGiantCollapse() && marsFullyTerraformed) {
			state.habitableGraceTicks++;
			if (level.getServer() != null) {
				ServerLevel ow = level.getServer().overworld();
				var owPhase = com.galacticpurpose.climate.SolarInstabilityCalculator.evaluate(
					ow.getDayTime() / 24000L, ow.getDayTime() % 24000L, true, false, false, ModConfig.get()
				).phase();
				if (owPhase == com.galacticpurpose.climate.CollapsePhase.TERMINAL
					&& state.habitableGraceTicks < RED_GIANT_HABITABLE_GRACE_TICKS - 60) {
					state.habitableGraceTicks = RED_GIANT_HABITABLE_GRACE_TICKS - 60;
				}
			}
			if (state.habitableGraceTicks >= RED_GIANT_HABITABLE_GRACE_TICKS) {
				state.activateRedGiant(level, true);
			}
		}

		// 5. Red Giant Solar Storm cycle, Magnetosphere-mitigated CME stripping & thermal heat
		if (state.redGiantActive) {
			state.stormCycleTicks++;
			StormSnapshot currentStorm = SolarStormCalculator.evaluate(
				true,
				state.stormCycleTicks,
				true,
				false,
				false
			);
			if (currentStorm.phase() == SolarStormPhase.ACTIVE) {
				if (level.getGameTime() % 4L == 0L) {
					spawnSolarStormImpactParticles(level);
				}
				if (level.getGameTime() % 20L != 0L) {
					drainStormSuitsPerTick(level);
				}
			} else if (currentStorm.phase() == SolarStormPhase.WARNING && level.getGameTime() % 20L == 0L) {
				spawnSolarStormWarningParticles(level);
			}
			if (currentStorm.phase() != SolarStormPhase.ACTIVE && !LAST_STORM_LEAKAGE.isEmpty()) {
				LAST_STORM_LEAKAGE.clear();
			}
			if (level.getGameTime() % 20L == 0L) {
				// Magnetosphere Dipole Network protects Martian atmosphere from CME particle stripping!
				if (currentStorm.phase() == SolarStormPhase.ACTIVE) {
					float stripMult = MarsMagnetosphereRules.atmosphereStrippingMultiplier(state.magnetosphereMask);
					if (stripMult > 0.01f) {
						state.addProgress(-6.0 * stripMult, -8.0 * stripMult, -10.0 * stripMult);
					}
				}
				state.evaluateAndApplySolarStorm(level);
				state.setDirty();
				state.syncDimension(level);
			}
		} else if (level.getGameTime() % 40L == 0L) {
			state.syncDimensionIfThrottled(level);
		}
	}

	private static void tickBuiltinMarsEnvironment(ServerLevel level, MarsProgressSnapshot snap) {
		boolean gcLoaded = SpaceCompatManager.get().isGalacticraftLoaded();
		for (ServerPlayer player : level.players()) {
			if (!player.isAlive()) {
				continue;
			}
			// Authentic 0.38g Martian surface gravity
			com.galacticpurpose.exoplanet.ExoplanetHazardTicker.applyExoplanetGravity(player, 0.38f);

			// Ambient rusty dust motes on un-terraformed Mars
			if (snap.oxygenPercent() < 65.0f && level.random.nextInt(2) == 0) {
				level.sendParticles(
					player, net.minecraft.core.particles.ParticleTypes.ASH, false,
					player.getX(), player.getY() + 2.2, player.getZ(),
					4, 9.0, 2.5, 9.0, 0.02
				);
			}

			// Thin unbreathable Martian CO2 atmosphere until terraforming reaches 100% O2 (skipped if GC5 handles oxygen)
			if (gcLoaded || snap.breathable() || player.isCreative() || player.isSpectator()) {
				continue;
			}
			boolean inShip = player.getVehicle() instanceof InterstellarShipEntity;
			boolean sealedSuit = LeadArmorItem.hasFullSuit(player)
				|| com.galacticpurpose.item.ThermalArmorItem.hasFullSuit(player)
				|| com.galacticpurpose.item.PressureArmorItem.hasFullSuit(player);
			if (inShip || sealedSuit) {
				continue;
			}
			BlockPos eyePos = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
			if (RadiationShelterChecker.isPositionShielded(level, eyePos)) {
				continue;
			}
			player.hurt(level.damageSources().drown(), 1.5f);
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.mars_no_oxygen")
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				true
			);
		}
	}

	private static void spawnSolarStormWarningParticles(ServerLevel level) {
		MarsTerraformingState st = get(level);
		for (ServerPlayer player : level.players()) {
			if (!player.isAlive() || st.isPositionMagnetoShielded(player.getX(), player.getZ())) {
				continue;
			}
			for (int i = 0; i < 6; i++) {
				double ox = (level.random.nextDouble() - 0.5) * 28.0;
				double oz = (level.random.nextDouble() - 0.5) * 28.0;
				double oy = 8.0 + level.random.nextDouble() * 14.0;
				level.sendParticles(
					net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
					player.getX() + ox,
					player.getY() + oy,
					player.getZ() + oz,
					2,
					0.4,
					0.4,
					0.4,
					0.08
				);
			}
		}
	}

	private static void spawnSolarStormImpactParticles(ServerLevel level) {
		MarsTerraformingState st = get(level);
		for (ServerPlayer player : level.players()) {
			if (!player.isAlive() || st.isPositionMagnetoShielded(player.getX(), player.getZ())) {
				continue;
			}
			for (int i = 0; i < 10; i++) {
				double ox = (level.random.nextDouble() - 0.5) * 24.0;
				double oz = (level.random.nextDouble() - 0.5) * 24.0;
				double oy = 3.0 + level.random.nextDouble() * 13.0;
				double px = player.getX() + ox;
				double py = player.getY() + oy;
				double pz = player.getZ() + oz;
				BlockPos hitPos = BlockPos.containing(px, py, pz);
				if (RadiationShelterChecker.isFastOverheadShielded(level, hitPos)) {
					continue;
				}
				level.sendParticles(
					(i % 2 == 0)
						? net.minecraft.core.particles.ParticleTypes.FLAME
						: net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
					px,
					py,
					pz,
					1,
					0.15,
					-0.35,
					0.15,
					0.18
				);
			}
		}
	}

	private void evaluateAndApplySolarStorm(ServerLevel level) {
		StormSnapshot storm = SolarStormCalculator.evaluate(
			this.redGiantActive,
			this.stormCycleTicks,
			true,
			false,
			false
		);

		boolean fullGlobalShield = MarsMagnetosphereRules.activeTowerCount(this.magnetosphereMask) >= MarsMagnetosphereRules.SECTOR_COUNT;
		if (storm.phase() != this.lastAnnouncedStormPhase) {
			this.lastAnnouncedStormPhase = storm.phase();
			if (!fullGlobalShield) {
				if (storm.phase() == SolarStormPhase.WARNING) {
					broadcastToDimension(level, Component.translatable(
						"message.galacticpurpose.storm_warning",
						storm.secondsUntilImpact()
					).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
					broadcastSound(level, com.galacticpurpose.network.ClientSoundEventPayload.EVENT_STORM_WARNING, 0.72f, 1.0f);
				} else if (storm.phase() == SolarStormPhase.ACTIVE) {
					broadcastToDimension(level, Component.translatable(
						"message.galacticpurpose.storm_active",
						storm.secondsRemaining()
					).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
					broadcastSound(level, com.galacticpurpose.network.ClientSoundEventPayload.EVENT_STORM_STRIKE, 0.80f, 0.92f);
				} else if (storm.phase() == SolarStormPhase.COUNTDOWN) {
					broadcastToDimension(level, Component.translatable("message.galacticpurpose.storm_cleared")
						.withStyle(ChatFormatting.AQUA));
				}
			}
		}

		if (storm.phase() != SolarStormPhase.ACTIVE) {
			return;
		}

		for (ServerPlayer player : level.players()) {
			if (!player.isAlive()) {
				continue;
			}
			// Inside a Local Magnetosphere Spire dome (96m) OR under the complete 6/6 planetary magnetosphere:
			// ALL charged CME storm particles, radiation & storm effects are deflected completely!
			if (isPositionMagnetoShielded(player.getX(), player.getZ())) {
				LAST_STORM_LEAKAGE.put(player.getUUID(), 0.0);
				continue;
			}
			boolean inShip = player.getVehicle() instanceof InterstellarShipEntity;
			BlockPos eyePos = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
			RadiationShelterChecker.ShelterAssessment shelter = RadiationShelterChecker.evaluateShelter(level, eyePos);
			double effectiveLeakage = inShip ? 0.0 : shelter.leakagePercent();
			LAST_STORM_LEAKAGE.put(player.getUUID(), effectiveLeakage);
			boolean leadSuit = LeadArmorItem.hasFullSuit(player);

			if (effectiveLeakage > 0.1 && leadSuit && !player.isCreative() && !player.isSpectator()) {
				leadSuit = SuitEnergyHelper.tryConsumeShieldEnergy(player, SuitEnergyHelper.HazardMode.MARS_CME_STORM, 1);
				if (!leadSuit) {
					SuitEnergyHelper.notifyShieldDepleted(player, level.getGameTime());
				}
			}

			if (!leadSuit && effectiveLeakage > 0.01 && effectiveLeakage < 99.99) {
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.storm_breach_warning",
						Math.max(1, Math.round((float) effectiveLeakage))
					).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
					true
				);
			}

			if (player.isCreative() || player.isSpectator()) {
				continue;
			}

			StormSnapshot playerStorm = SolarStormCalculator.evaluateWithLeakage(
				this.redGiantActive,
				this.stormCycleTicks,
				effectiveLeakage / 100.0,
				leadSuit
			);
			float radMult = MarsMagnetosphereRules.cmeRadiationMultiplier(this.magnetosphereMask);
			float finalRadDamage = playerStorm.radiationDamage() * radMult;
			if (finalRadDamage > 0.05f) {
				player.hurt(
					level.damageSources().source(ModDamageTypes.SOLAR_STORM_RADIATION),
					finalRadDamage
				);
			}
			// Infrared Red Giant thermal heat still reaches exposed ground outside shelter/thermal suit
			if (effectiveLeakage > 0.25 && !inShip && !com.galacticpurpose.item.ThermalArmorItem.hasFullSuit(player)
				&& level.getGameTime() % 60L == 0L) {
				player.hurt(level.damageSources().source(ModDamageTypes.SOLAR_RADIATION), 1.5f);
			}
		}
	}

	private static void drainStormSuitsPerTick(ServerLevel level) {
		MarsTerraformingState st = get(level);
		for (ServerPlayer player : level.players()) {
			if (!player.isAlive() || player.isCreative() || player.isSpectator() || !LeadArmorItem.hasFullSuit(player)) {
				continue;
			}
			if (player.getVehicle() instanceof InterstellarShipEntity || st.isPositionMagnetoShielded(player.getX(), player.getZ())) {
				continue;
			}
			Double leakage = LAST_STORM_LEAKAGE.get(player.getUUID());
			if (leakage == null) {
				BlockPos eyePos = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
				leakage = RadiationShelterChecker.evaluateShelter(level, eyePos).leakagePercent();
				LAST_STORM_LEAKAGE.put(player.getUUID(), leakage);
			}
			if (leakage > 0.1) {
				if (!SuitEnergyHelper.tryConsumeShieldEnergy(player, SuitEnergyHelper.HazardMode.MARS_CME_STORM, 1)) {
					SuitEnergyHelper.notifyShieldDepleted(player, level.getGameTime());
				}
			}
		}
	}

	private static void broadcastSound(ServerLevel level, int soundEventId, float volume, float pitch) {
		com.galacticpurpose.network.ClientSoundEventPayload payload =
			new com.galacticpurpose.network.ClientSoundEventPayload(soundEventId, volume, pitch);
		for (ServerPlayer player : level.players()) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	private static void broadcastToDimension(ServerLevel level, Component message) {
		for (ServerPlayer player : level.players()) {
			player.displayClientMessage(message, false);
		}
	}

	public static MarsTerraformingState get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
	}

	private static MarsTerraformingState load(CompoundTag tag, HolderLookup.Provider registries) {
		MarsTerraformingState state = new MarsTerraformingState();
		state.heatPoints = MarsTerraformingCalculator.clampPoints(tag.getDouble(TAG_HEAT));
		state.pressurePoints = MarsTerraformingCalculator.clampPoints(tag.getDouble(TAG_PRESSURE));
		state.oxygenPoints = MarsTerraformingCalculator.clampPoints(tag.getDouble(TAG_OXYGEN));
		state.redGiantActive = tag.getBoolean(TAG_RED_GIANT);
		state.redGiantTriggeredOnce = tag.getBoolean(TAG_RED_GIANT_TRIGGERED);
		state.stormCycleTicks = Math.max(0L, tag.getLong(TAG_STORM_TICKS));
		state.lastAnnouncedStormPhase = SolarStormPhase.byOrdinal(tag.getInt(TAG_STORM_ANNOUNCED));
		state.announcedWater = tag.getBoolean(TAG_ANNOUNCED_WATER);
		state.announcedFlora = tag.getBoolean(TAG_ANNOUNCED_FLORA);
		state.announcedBreathable = tag.getBoolean(TAG_ANNOUNCED_BREATHABLE);
		state.magnetosphereMask = tag.getInt(TAG_MAGNETOSPHERE_MASK) & MarsMagnetosphereRules.ALL_SECTORS_MASK;
		state.planetaryStage = Math.max(0, Math.min(3, tag.getInt(TAG_PLANETARY_STAGE)));
		state.habitableGraceTicks = Math.max(0, tag.getInt(TAG_HABITABLE_GRACE_TICKS));
		return state;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putDouble(TAG_HEAT, this.heatPoints);
		tag.putDouble(TAG_PRESSURE, this.pressurePoints);
		tag.putDouble(TAG_OXYGEN, this.oxygenPoints);
		tag.putBoolean(TAG_RED_GIANT, this.redGiantActive);
		tag.putBoolean(TAG_RED_GIANT_TRIGGERED, this.redGiantTriggeredOnce);
		tag.putLong(TAG_STORM_TICKS, this.stormCycleTicks);
		tag.putInt(TAG_STORM_ANNOUNCED, this.lastAnnouncedStormPhase.ordinal());
		tag.putBoolean(TAG_ANNOUNCED_WATER, this.announcedWater);
		tag.putBoolean(TAG_ANNOUNCED_FLORA, this.announcedFlora);
		tag.putBoolean(TAG_ANNOUNCED_BREATHABLE, this.announcedBreathable);
		tag.putInt(TAG_MAGNETOSPHERE_MASK, this.magnetosphereMask);
		tag.putInt(TAG_PLANETARY_STAGE, this.planetaryStage);
		tag.putInt(TAG_HABITABLE_GRACE_TICKS, this.habitableGraceTicks);
		return tag;
	}

	public int magnetosphereMask() {
		return this.magnetosphereMask;
	}

	public void heartbeatLocalMagnetosphereDome(BlockPos towerPos, long gameTime) {
		this.activeLocalShields.put(towerPos.immutable(), gameTime);
	}

	public void removeLocalMagnetosphereDome(BlockPos towerPos) {
		this.activeLocalShields.remove(towerPos);
	}

	public boolean isPositionMagnetoShielded(double x, double z) {
		if (MarsMagnetosphereRules.activeTowerCount(this.magnetosphereMask) >= MarsMagnetosphereRules.SECTOR_COUNT) {
			return true;
		}
		double r2 = LOCAL_MAGNETO_DOME_RADIUS * LOCAL_MAGNETO_DOME_RADIUS;
		for (BlockPos p : this.activeLocalShields.keySet()) {
			double dx = x - (p.getX() + 0.5);
			double dz = z - (p.getZ() + 0.5);
			if (dx * dx + dz * dz <= r2) {
				return true;
			}
		}
		return false;
	}

	public void activateMagnetosphereSector(ServerLevel level, int sectorIndex) {
		if (sectorIndex < 0 || sectorIndex >= MarsMagnetosphereRules.SECTOR_COUNT) {
			return;
		}
		int bit = 1 << sectorIndex;
		if ((this.magnetosphereMask & bit) == 0) {
			this.magnetosphereMask |= bit;
			this.setDirty();
			int count = MarsMagnetosphereRules.activeTowerCount(this.magnetosphereMask);
			broadcastToDimension(level, Component.translatable(
				"message.galacticpurpose.magneto_sector_online",
				sectorIndex + 1,
				count,
				Math.round(MarsMagnetosphereRules.magneticShieldFraction(this.magnetosphereMask) * 100.0f)
			).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
			syncDimension(level);
		}
	}

	public void addProgress(double deltaHeat, double deltaPressure, double deltaOxygen) {
		double nextHeat = MarsTerraformingCalculator.clampPoints(this.heatPoints + deltaHeat);
		double nextPressure = MarsTerraformingCalculator.clampPoints(this.pressurePoints + deltaPressure);
		double nextOxygen = MarsTerraformingCalculator.clampPoints(this.oxygenPoints + deltaOxygen);

		if (nextHeat != this.heatPoints || nextPressure != this.pressurePoints || nextOxygen != this.oxygenPoints) {
			this.heatPoints = nextHeat;
			this.pressurePoints = nextPressure;
			this.oxygenPoints = nextOxygen;
			this.setDirty();
		}
	}

	public void setPercents(float heatPct, float pressurePct, float oxygenPct) {
		this.heatPoints = MarsTerraformingCalculator.clampPoints((heatPct / 100.0) * MarsTerraformingCalculator.MAX_POINTS);
		this.pressurePoints = MarsTerraformingCalculator.clampPoints((pressurePct / 100.0) * MarsTerraformingCalculator.MAX_POINTS);
		this.oxygenPoints = MarsTerraformingCalculator.clampPoints((oxygenPct / 100.0) * MarsTerraformingCalculator.MAX_POINTS);
		this.setDirty();
	}

	public void activateRedGiant(ServerLevel level, boolean active) {
		this.redGiantActive = active;
		if (active) {
			this.redGiantTriggeredOnce = true;
			this.stormCycleTicks = 0L;
			this.lastAnnouncedStormPhase = SolarStormPhase.COUNTDOWN;
			broadcastToDimension(level, Component.translatable("message.galacticpurpose.red_giant_started")
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
		} else {
			this.lastAnnouncedStormPhase = SolarStormPhase.DORMANT;
		}
		this.setDirty();
		this.syncDimension(level);
	}

	public void setStormPhaseForTesting(ServerLevel level, SolarStormPhase phase) {
		this.redGiantActive = true;
		this.redGiantTriggeredOnce = true;
		this.stormCycleTicks = switch (phase) {
			case WARNING -> SolarStormCalculator.WARNING_START_SECOND * 20L;
			case ACTIVE -> SolarStormCalculator.IMPACT_START_SECOND * 20L;
			default -> 0L;
		};
		this.lastAnnouncedStormPhase = SolarStormPhase.DORMANT;
		this.setDirty();
		this.syncDimension(level);
	}

	public boolean isRedGiantActive() {
		return this.redGiantActive;
	}

	public long getStormCycleTicks() {
		return this.stormCycleTicks;
	}

	public MarsProgressSnapshot snapshot() {
		return MarsTerraformingCalculator.snapshot(this.heatPoints, this.pressurePoints, this.oxygenPoints);
	}

	public void syncDimensionIfThrottled(ServerLevel level) {
		long now = level.getGameTime();
		if (now - this.lastSyncGameTime < 20L) {
			return;
		}
		this.lastSyncGameTime = now;
		syncDimension(level);
	}

	public void syncDimension(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			ServerPlayNetworking.send(player, toPayload(level, player));
		}
	}

	public static void syncPlayer(ServerPlayer player) {
		ServerLevel level = player.serverLevel();
		if (!SpaceCompatManager.get().isMars(level)) {
			ServerPlayNetworking.send(player, MarsSyncPayload.inactive());
			return;
		}
		ServerPlayNetworking.send(player, get(level).toPayload(level, player));
	}

	private MarsSyncPayload toPayload(ServerLevel level, ServerPlayer player) {
		StormSnapshot storm = SolarStormCalculator.evaluate(
			this.redGiantActive,
			this.stormCycleTicks,
			true,
			false,
			false
		);
		int timer = storm.phase() == SolarStormPhase.ACTIVE
			? storm.secondsRemaining()
			: storm.secondsUntilImpact();
		float leakPct = 100.0f;
		if (player != null) {
			BlockPos eyePos = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
			leakPct = (float) RadiationShelterChecker.evaluateShelter(level, eyePos).leakagePercent();
		}
		boolean shielded = player != null && isPositionMagnetoShielded(player.getX(), player.getZ());
		return new MarsSyncPayload(
			true,
			(float) this.heatPoints,
			(float) this.pressurePoints,
			(float) this.oxygenPoints,
			this.redGiantActive,
			storm.phase().ordinal(),
			timer,
			leakPct,
			this.magnetosphereMask,
			shielded
		);
	}
}
