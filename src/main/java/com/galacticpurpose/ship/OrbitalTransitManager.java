package com.galacticpurpose.ship;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.block.StarshipCargoLockerBlockEntity;
import com.galacticpurpose.block.StellarControlConsoleBlockEntity;
import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.exoplanet.ExoplanetLandmarkBuilder;
import com.galacticpurpose.network.ClientSoundEventPayload;
import com.galacticpurpose.network.OrbitalTransitSyncPayload;
import com.galacticpurpose.network.StarshipActionPayload;
import com.galacticpurpose.network.StarshipInputPayload;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.stellar.StellarEngineeringCalculator;
import com.galacticpurpose.stellar.StellarEngineeringState;
import com.galacticpurpose.stellar.StellarVantageMode;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import com.galacticpurpose.wormhole.WormholeLinkCalculator;
import com.galacticpurpose.wormhole.WormholeLinkRegistry;
import com.galacticpurpose.wormhole.WormholeReturnState;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Coordinates the complete Interstellar Spaceflight loop:
 * Magnetic Runway Launch into 45x41x45 Colossal Wormhole -> Walkable Panoramic-Glass Cabin (60s Guided Orbital Cruise) ->
 * Atmospheric Re-Entry -> Automated Propulsive Natural-Terrain Descent ->
 * Exoplanet Landmark Exploration & Refueling -> Origin Wormhole Link Check ->
 * ~55s Planetary Atmospheric Climb -> 60s Return Space Cruise -> Origin Observatory Emergence!
 */
public final class OrbitalTransitManager {
	public static final ResourceKey<Level> ORBITAL_TRANSIT_KEY =
		ResourceKey.create(Registries.DIMENSION, GalacticPurpose.id("orbital_transit"));

	private static final int CRUISE_DURATION_TICKS = StarshipFlightPhysics.CRUISE_DURATION_TICKS;
	private static final int REENTRY_DURATION_TICKS = StarshipFlightPhysics.REENTRY_DURATION_TICKS;
	public static final int VANTAGE_WARP_DURATION_TICKS = 80;

	private OrbitalTransitManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(OrbitalTransitManager::tickServer);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer joined = handler.player;
			if (isInOrbitalTransit(joined) && OrbitalTransitState.get(server).getSession(joined.getUUID()) == null) {
				// Rescue a crewmate who disconnected before their co-op ship completed landing!
				ServerLevel fallback = com.galacticpurpose.compat.SpaceCompatManager.resolveMarsLevel(server);
				if (fallback == null) {
					fallback = server.overworld();
				}
				BlockPos sp = fallback.dimension().equals(Level.OVERWORLD)
					? fallback.getSharedSpawnPos()
					: new BlockPos(0, Math.max(fallback.getMinBuildHeight() + 12,
						fallback.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0)), 0);
				joined.teleportTo(fallback, sp.getX() + 0.5, sp.getY() + 1.0, sp.getZ() + 0.5, 0.0f, 0.0f);
			}
			syncPlayer(joined);
		});

		ServerPlayNetworking.registerGlobalReceiver(StarshipActionPayload.TYPE, (payload, context) ->
			context.server().execute(() -> handleAction(context.player(), payload.actionId())));

		ServerPlayNetworking.registerGlobalReceiver(StarshipInputPayload.TYPE, (payload, context) ->
			context.server().execute(() -> {
				if (context.player().getVehicle() instanceof InterstellarShipEntity ship) {
					ship.receiveManualPilotInput(context.player(), payload);
				}
			}));

		// Prevent hull breach, cargo-locker duplication, and free endgame block farming inside orbital_transit
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
			if (world.dimension().equals(ORBITAL_TRANSIT_KEY) && !player.isCreative()) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.orbital_hull_locked").withStyle(ChatFormatting.YELLOW),
					true
				);
				return false;
			}
			return true;
		});

		UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			if (!world.dimension().equals(ORBITAL_TRANSIT_KEY) || player.isCreative()) {
				return InteractionResult.PASS;
			}
			ItemStack held = player.getItemInHand(hand);
			if (held.getItem() instanceof BlockItem || held.getItem() instanceof BucketItem) {
				// Allow interacting with bridge stations (non-sneaking clicks route to block's useWithoutItem/useItemOn)
				if (!player.isShiftKeyDown() && world.getBlockEntity(hitResult.getBlockPos()) != null) {
					return InteractionResult.PASS;
				}
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.orbital_hull_locked").withStyle(ChatFormatting.YELLOW),
					true
				);
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
	}

	private static void restoreBridgeConsole(
		ServerLevel transitLevel,
		OrbitalTransitState state,
		java.util.UUID playerId,
		int slotIndex,
		MinecraftServer server
	) {
		CompoundTag consoleTag = state.getBridgeConsoleTag(playerId);
		if (consoleTag.isEmpty()) {
			return;
		}
		BlockPos consolePos = OrbitalShipCabinBuilder.helmPos(slotIndex).offset(1, 0, 0);
		if (transitLevel.getBlockEntity(consolePos) instanceof StellarControlConsoleBlockEntity console) {
			console.importStateTag(consoleTag, server.registryAccess());
		}
	}

	private static void persistBridgeConsole(
		ServerLevel transitLevel,
		OrbitalTransitState state,
		java.util.UUID playerId,
		int slotIndex,
		MinecraftServer server
	) {
		BlockPos consolePos = OrbitalShipCabinBuilder.helmPos(slotIndex).offset(1, 0, 0);
		if (transitLevel.getBlockEntity(consolePos) instanceof StellarControlConsoleBlockEntity console) {
			state.setBridgeConsoleTag(playerId, console.exportStateTag(server.registryAccess()));
		}
	}

	public static boolean isInOrbitalTransit(ServerPlayer player) {
		return player.serverLevel().dimension().equals(ORBITAL_TRANSIT_KEY);
	}

	public static StellarVantageMode getPlayerVantageMode(ServerPlayer player) {
		if (player == null || player.server == null || !isInOrbitalTransit(player)) {
			return StellarVantageMode.NONE;
		}
		OrbitalTransitState.TransitSession session = OrbitalTransitState.get(player.server).getSession(player.getUUID());
		return session != null ? session.vantageMode : StellarVantageMode.NONE;
	}

	private static List<ServerPlayer> collectLaunchCrew(ServerPlayer primary, InterstellarShipEntity ship) {
		if (ship != null) {
			return ship.collectSeatedCrew(primary);
		}
		return primary != null ? List.of(primary) : List.of();
	}

	private static List<UUID> toUuidList(List<ServerPlayer> crew) {
		List<UUID> ids = new ArrayList<>(crew.size());
		for (ServerPlayer sp : crew) {
			if (sp != null) {
				ids.add(sp.getUUID());
			}
		}
		return ids;
	}

	private static List<ServerPlayer> resolveOnlineCrew(MinecraftServer server, OrbitalTransitState.TransitSession session) {
		List<ServerPlayer> result = new ArrayList<>();
		if (server == null || session == null) {
			return result;
		}
		Set<UUID> seen = new LinkedHashSet<>();
		for (UUID id : session.crewIds) {
			if (id != null && seen.add(id)) {
				ServerPlayer sp = server.getPlayerList().getPlayer(id);
				if (sp != null && sp.isAlive()) {
					result.add(sp);
				}
			}
		}
		if (result.isEmpty() && session.playerId != null && seen.add(session.playerId)) {
			ServerPlayer lead = server.getPlayerList().getPlayer(session.playerId);
			if (lead != null && lead.isAlive()) {
				result.add(lead);
			}
		}
		return result;
	}

	private static void forEachCrew(MinecraftServer server, OrbitalTransitState.TransitSession session, Consumer<ServerPlayer> action) {
		for (ServerPlayer member : resolveOnlineCrew(server, session)) {
			action.accept(member);
		}
	}

	private static void ejectAndDiscardShip(InterstellarShipEntity ship, List<ServerPlayer> crew) {
		for (ServerPlayer member : crew) {
			member.stopRiding();
		}
		if (ship != null) {
			ship.ejectPassengers();
			ship.discard();
		}
	}

	public static boolean beginStellarVantageTransit(
		ServerPlayer player,
		InterstellarShipEntity ship,
		StellarVantageMode vantageMode
	) {
		if (player == null || player.server == null || vantageMode == null || vantageMode == StellarVantageMode.NONE) {
			return false;
		}
		MinecraftServer server = player.server;
		ServerLevel transitLevel = server.getLevel(ORBITAL_TRANSIT_KEY);
		if (transitLevel == null) {
			player.displayClientMessage(Component.translatable("message.galacticpurpose.orbital_transit_unavailable").withStyle(ChatFormatting.RED), false);
			return false;
		}
		int jumpCost = player.isCreative() ? 0 : StellarEngineeringCalculator.VANTAGE_JUMP_FUEL_COST;
		if (ship != null && !player.isCreative() && ship.fuelUnits() < jumpCost) {
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.ship_relocate_no_fuel", jumpCost, ship.fuelUnits())
					.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				false
			);
			return false;
		}
		List<ServerPlayer> crew = collectLaunchCrew(player, ship);
		ResourceLocation originDim = player.serverLevel().dimension().location();
		BlockPos anchorPos = ship != null ? ship.blockPosition() : player.blockPosition();
		CompoundTag cargo = ship != null ? ship.exportCargoTag(server.registryAccess()) : new CompoundTag();
		int fuel = ship != null ? Math.max(0, ship.fuelUnits() - jumpCost) : 2000;
		long energy = ship != null ? ship.energyStored() : 250_000L;
		ejectAndDiscardShip(ship, crew);

		OrbitalTransitState state = OrbitalTransitState.get(server);
		state.setDimensionLaunchAnchor(originDim, anchorPos);
		OrbitalTransitState.TransitSession session = state.createSharedSession(
			toUuidList(crew), true, ExoplanetRoute.SANCTUARY, originDim, anchorPos, fuel, energy, cargo
		);
		session.vantageMode = vantageMode;
		session.vantageWarpTicks = 0;
		session.landOnEarth = false;
		session.elapsedTicks = 0;
		session.startFuel = fuel;
		session.plannedFuelBurn = 0;
		state.setDirty();

		OrbitalShipCabinBuilder.buildCabin(transitLevel, session.slotIndex, session.cargoTag, server.registryAccess());
		restoreBridgeConsole(transitLevel, state, session.playerId, session.slotIndex, server);
		for (int i = 0; i < crew.size(); i++) {
			ServerPlayer member = crew.get(i);
			BlockPos spawn = OrbitalShipCabinBuilder.crewSpawnPos(session.slotIndex, i);
			member.setPortalCooldown(80);
			member.teleportTo(transitLevel, spawn.getX() + 0.5, spawn.getY() + 0.1, spawn.getZ() + 0.5, 0.0f, 0.0f);
			com.galacticpurpose.exoplanet.ExoplanetHazardTicker.syncPlayer(member);
			StellarEngineeringState.syncPlayer(member);
			ServerPlayNetworking.send(member, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_WORMHOLE_WARP, 0.72f, 1.08f));
			syncPlayer(member);
		}
		return true;
	}

	public static boolean switchOrLaunchVantage(ServerPlayer player, StellarVantageMode targetMode) {
		if (player == null || player.server == null || targetMode == null || targetMode == StellarVantageMode.NONE) {
			return false;
		}
		if (isInOrbitalTransit(player)) {
			OrbitalTransitState state = OrbitalTransitState.get(player.server);
			OrbitalTransitState.TransitSession session = state.getSession(player.getUUID());
			if (session == null || session.reentryActive) {
				return false;
			}
			if (session.vantageMode == targetMode && session.vantageWarpTicks >= VANTAGE_WARP_DURATION_TICKS) {
				return true;
			}
			session.vantageMode = targetMode;
			session.vantageWarpTicks = 0;
			session.landOnEarth = false;
			session.elapsedTicks = 0;
			state.setDirty();
			forEachCrew(player.server, session, member -> {
				StellarEngineeringState.syncPlayer(member);
				syncPlayer(member);
				ServerPlayNetworking.send(member, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_WORMHOLE_WARP, 0.70f, 1.12f));
			});
			return true;
		}

		InterstellarShipEntity candidate = null;
		if (player.getVehicle() instanceof InterstellarShipEntity mounted) {
			candidate = mounted;
		} else {
			var nearby = player.serverLevel().getEntitiesOfClass(
				InterstellarShipEntity.class,
				player.getBoundingBox().inflate(32.0),
				s -> s.isAlive() && s.shipMode() == InterstellarShipEntity.MODE_PARKED
			);
			if (!nearby.isEmpty()) {
				candidate = nearby.get(0);
			}
		}
		if (candidate == null && !player.isCreative()) {
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.stellar_need_ranger").withStyle(ChatFormatting.GOLD),
				false
			);
			return false;
		}
		return beginStellarVantageTransit(player, candidate, targetMode);
	}

	public static boolean isPlayerInVantageWarp(ServerPlayer player) {
		if (player == null || player.server == null || !isInOrbitalTransit(player)) {
			return false;
		}
		OrbitalTransitState.TransitSession session = OrbitalTransitState.get(player.server).getSession(player.getUUID());
		return session != null && session.vantageMode != StellarVantageMode.NONE
			&& session.vantageWarpTicks < VANTAGE_WARP_DURATION_TICKS;
	}

	public static boolean isOriginNonEarth(ServerPlayer player) {
		if (player == null || player.server == null || !isInOrbitalTransit(player)) {
			return false;
		}
		OrbitalTransitState.TransitSession session = OrbitalTransitState.get(player.server).getSession(player.getUUID());
		return session != null && session.originDimId != null
			&& !session.originDimId.equals(Level.OVERWORLD.location());
	}

	public static boolean engageReturnFromVantage(ServerPlayer player) {
		return engageVantageDeparture(player, true);
	}

	public static boolean engageReturnToOriginBase(ServerPlayer player) {
		return engageVantageDeparture(player, false);
	}

	private static boolean engageVantageDeparture(ServerPlayer player, boolean landEarthIfInEarthOrbit) {
		if (player == null || player.server == null || !isInOrbitalTransit(player)) {
			return false;
		}
		OrbitalTransitState state = OrbitalTransitState.get(player.server);
		OrbitalTransitState.TransitSession session = state.getSession(player.getUUID());
		if (session == null || session.vantageMode == StellarVantageMode.NONE || session.reentryActive) {
			return false;
		}
		if (session.vantageWarpTicks < VANTAGE_WARP_DURATION_TICKS) {
			int secLeft = Math.max(1, (VANTAGE_WARP_DURATION_TICKS - session.vantageWarpTicks + 19) / 20);
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.orbital_wait_arrival", secLeft)
					.withStyle(ChatFormatting.YELLOW),
				true
			);
			return false;
		}
		session.landOnEarth = landEarthIfInEarthOrbit && session.vantageMode == StellarVantageMode.EARTH_ORBIT_GENESIS;
		session.reentryActive = true;
		session.reentryTicks = 0;
		state.setDirty();
		Component departMsg = Component.translatable(session.landOnEarth
			? "message.galacticpurpose.orbital_engaging_earth_landing"
			: "message.galacticpurpose.orbital_entering_wormhole"
		).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		forEachCrew(player.server, session, member -> {
			ServerPlayNetworking.send(member, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE, 0.68f, 1.08f));
			member.displayClientMessage(departMsg, false);
			syncPlayer(member);
		});
		return true;
	}

	/**
	 * Launches the player & their seated crew aboard their Horizon Lander out of a 45x41x45 Colossal Wormhole
	 * straight into the shared walkable orbital cruise cabin above the destination exoplanet!
	 */
	public static void beginOutboundTransit(
		ServerPlayer player,
		InterstellarShipEntity ship,
		ExoplanetRoute route,
		ResourceLocation originDimId,
		BlockPos originCorePos
	) {
		MinecraftServer server = player.server;
		List<ServerPlayer> crew = collectLaunchCrew(player, ship);
		ServerLevel transitLevel = server.getLevel(ORBITAL_TRANSIT_KEY);
		if (transitLevel == null) {
			ServerLevel destLevel = server.getLevel(ResourceKey.create(Registries.DIMENSION, route.dimensionId()));
			if (destLevel != null) {
				CompoundTag cargo = ship != null ? ship.exportCargoTag(server.registryAccess()) : new CompoundTag();
				int fuel = ship != null ? ship.fuelUnits() : 2000;
				long energy = ship != null ? ship.energyStored() : 250_000L;
				ejectAndDiscardShip(ship, crew);
				ExoplanetLandmarkBuilder.ensureLandmarkBuilt(destLevel, route);
				StarshipLandingCalculator.LandingSite site = StarshipLandingCalculator.findNaturalLandingSite(destLevel, route);
				double startY = Math.min(destLevel.getMaxBuildHeight() - 12, site.y() + StarshipLandingCalculator.ENTRY_START_ALTITUDE);
				InterstellarShipEntity landedShip = InterstellarShipEntity.spawnForAutoDescent(
					destLevel, site.x() + 0.5, startY, site.z() + 0.5, site.y(), site.hydroPontoon(),
					fuel, energy, cargo, server.registryAccess(), originDimId, originCorePos
				);
				for (ServerPlayer member : crew) {
					member.setPortalCooldown(100);
					member.teleportTo(destLevel, site.x() + 0.5, startY, site.z() + 0.5, 180.0f, 18.0f);
					member.startRiding(landedShip, true);
					ServerPlayNetworking.send(member, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_WORMHOLE_WARP, 0.72f, 1.0f));
				}
			}
			return;
		}
		CompoundTag cargo = ship != null ? ship.exportCargoTag(server.registryAccess()) : new CompoundTag();
		int fuel = ship != null ? ship.fuelUnits() : 2000;
		long energy = ship != null ? ship.energyStored() : 250_000L;
		ejectAndDiscardShip(ship, crew);

		if (originDimId != null && originCorePos != null) {
			WormholeLinkRegistry.get(server).updateStatus(originDimId, originCorePos, WormholeLinkCalculator.LinkStatus.OPEN);
		}

		OrbitalTransitState state = OrbitalTransitState.get(server);
		if (originDimId != null && originCorePos != null) {
			state.setDimensionLaunchAnchor(originDimId, originCorePos);
		}
		OrbitalTransitState.TransitSession session = state.createSharedSession(
			toUuidList(crew), false, route, originDimId, originCorePos, fuel, energy, cargo
		);
		session.startFuel = fuel;
		session.plannedFuelBurn = Math.min(fuel, 250);
		state.setDirty();
		OrbitalShipCabinBuilder.buildCabin(transitLevel, session.slotIndex, session.cargoTag, server.registryAccess());
		restoreBridgeConsole(transitLevel, state, session.playerId, session.slotIndex, server);

		Component enterMsg = Component.translatable("message.galacticpurpose.orbital_outbound_entered", Component.translatable(route.translationKey()))
			.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
		for (int i = 0; i < crew.size(); i++) {
			ServerPlayer member = crew.get(i);
			BlockPos spawn = OrbitalShipCabinBuilder.crewSpawnPos(session.slotIndex, i);
			member.setPortalCooldown(80);
			member.teleportTo(transitLevel, spawn.getX() + 0.5, spawn.getY() + 0.1, spawn.getZ() + 0.5, 0.0f, 0.0f);
			com.galacticpurpose.exoplanet.ExoplanetHazardTicker.syncPlayer(member);
			ServerPlayNetworking.send(member, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_WORMHOLE_WARP, 0.72f, 1.0f));
			member.displayClientMessage(enterMsg, false);
			syncPlayer(member);
		}
	}

	/**
	 * Transitions the pilot & seated crew from their exoplanet orbital ascent into the shared return space cruise
	 * heading straight back toward their bound Origin Wormhole!
	 */
	public static void beginReturnTransit(ServerPlayer player, InterstellarShipEntity ship, ExoplanetRoute departedRoute) {
		MinecraftServer server = player.server;
		List<ServerPlayer> crew = collectLaunchCrew(player, ship);
		ServerLevel transitLevel = server.getLevel(ORBITAL_TRANSIT_KEY);
		CompoundTag cargo = ship.exportCargoTag(server.registryAccess());
		int ascentBurned = ship.ascentFuelBurned();
		int remainingCruiseBurn = Math.max(0, WormholeLinkCalculator.REQUIRED_ORBITAL_LAUNCH_FUEL - ascentBurned);
		int fuel = ship.fuelUnits();
		long energy = ship.energyStored();
		ResourceLocation originDim = ship.originDimId();
		BlockPos originPos = ship.originCorePos();

		ejectAndDiscardShip(ship, crew);

		if (transitLevel == null) {
			fuel = Math.max(0, fuel - remainingCruiseBurn);
			ServerLevel originLevel = originDim != null
				? server.getLevel(ResourceKey.create(Registries.DIMENSION, originDim))
				: null;
			if (originLevel == null) originLevel = server.overworld();
			int tx = originPos != null ? originPos.getX() + 26 : originLevel.getSharedSpawnPos().getX();
			int tz = originPos != null ? originPos.getZ() : originLevel.getSharedSpawnPos().getZ();
			originLevel.getChunk(tx >> 4, tz >> 4);
			int groundY = Math.max(originLevel.getMinBuildHeight() + 8,
				originLevel.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz));
			double startY = Math.min(originLevel.getMaxBuildHeight() - 12, groundY + 72.0);
			InterstellarShipEntity homeShip = InterstellarShipEntity.spawnForAutoDescent(
				originLevel, tx + 0.5, startY, tz + 0.5, groundY, false,
				fuel, energy, cargo, server.registryAccess(), originDim, originPos
			);
			for (ServerPlayer member : crew) {
				member.setPortalCooldown(100);
				member.teleportTo(originLevel, tx + 0.5, startY, tz + 0.5, member.getYRot(), 12.0f);
				member.startRiding(homeShip, true);
				ServerPlayNetworking.send(member, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_WORMHOLE_WARP, 0.72f, 1.0f));
			}
			return;
		}

		OrbitalTransitState state = OrbitalTransitState.get(server);
		OrbitalTransitState.TransitSession session = state.createSharedSession(
			toUuidList(crew), true, departedRoute, originDim, originPos, fuel, energy, cargo
		);
		session.startFuel = fuel;
		session.plannedFuelBurn = Math.min(fuel, remainingCruiseBurn);
		state.setDirty();
		OrbitalShipCabinBuilder.buildCabin(transitLevel, session.slotIndex, session.cargoTag, server.registryAccess());
		restoreBridgeConsole(transitLevel, state, session.playerId, session.slotIndex, server);

		Component retMsg = Component.translatable("message.galacticpurpose.orbital_return_entered")
			.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
		for (int i = 0; i < crew.size(); i++) {
			ServerPlayer member = crew.get(i);
			BlockPos spawn = OrbitalShipCabinBuilder.crewSpawnPos(session.slotIndex, i);
			member.setPortalCooldown(80);
			member.teleportTo(transitLevel, spawn.getX() + 0.5, spawn.getY() + 0.1, spawn.getZ() + 0.5, 0.0f, 0.0f);
			com.galacticpurpose.exoplanet.ExoplanetHazardTicker.syncPlayer(member);
			ServerPlayNetworking.send(member, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE, 0.68f, 1.05f));
			member.displayClientMessage(retMsg, false);
			syncPlayer(member);
		}
	}

	public static boolean canEngageSession(OrbitalTransitState.TransitSession session) {
		return session != null && !session.reentryActive && session.elapsedTicks >= CRUISE_DURATION_TICKS;
	}

	public static boolean canEngageAutoLanding(ServerPlayer player) {
		OrbitalTransitState state = OrbitalTransitState.get(player.server);
		return canEngageSession(state.getSession(player.getUUID()));
	}

	public static void engageAutoLandingOrWormhole(ServerPlayer player) {
		OrbitalTransitState state = OrbitalTransitState.get(player.server);
		OrbitalTransitState.TransitSession session = state.getSession(player.getUUID());
		if (session == null || session.reentryActive) {
			return;
		}
		if (session.vantageMode != StellarVantageMode.NONE) {
			engageReturnFromVantage(player);
			return;
		}
		if (session.elapsedTicks < CRUISE_DURATION_TICKS) {
			int secLeft = Math.max(1, (CRUISE_DURATION_TICKS - session.elapsedTicks + 19) / 20);
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.orbital_wait_arrival", secLeft)
					.withStyle(ChatFormatting.YELLOW),
				true
			);
			return;
		}
		session.reentryActive = true;
		session.reentryTicks = 0;
		state.setDirty();

		Component msg = (session.returning
			? Component.translatable("message.galacticpurpose.orbital_entering_wormhole")
			: Component.translatable("message.galacticpurpose.orbital_engaging_landing", Component.translatable(session.route.translationKey())))
			.copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		// Calm sci-fi bridge autopilot chime for the entire shared crew!
		forEachCrew(player.server, session, member -> {
			ServerPlayNetworking.send(member, new ClientSoundEventPayload(
				ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE,
				0.68f,
				session.returning ? 1.08f : 0.96f
			));
			member.displayClientMessage(msg, false);
			syncPlayer(member);
		});
	}

	private static void handleAction(ServerPlayer player, int actionId) {
		if (actionId == StarshipActionPayload.ACTION_ENGAGE_AUTO_LAND_OR_ENTER && isInOrbitalTransit(player)) {
			engageAutoLandingOrWormhole(player);
			return;
		}
		if (player.getVehicle() instanceof InterstellarShipEntity ship) {
			switch (actionId) {
				case StarshipActionPayload.ACTION_IGNITE_ORBITAL_LAUNCH -> ship.tryStartLaunchSequence(player);
				case StarshipActionPayload.ACTION_OPEN_CARGO -> ship.openStarshipScreen(player);
				case StarshipActionPayload.ACTION_TOGGLE_VECTOR_MODE,
					StarshipActionPayload.ACTION_TOGGLE_LANDING_GEAR,
					StarshipActionPayload.ACTION_CUT_THROTTLE,
					StarshipActionPayload.ACTION_TOGGLE_HOVER_MODE,
					StarshipActionPayload.ACTION_ENGAGE_MANUAL_AUTO_LAND -> ship.handlePilotAction(player, actionId);
			}
		}
	}

	private static void tickServer(MinecraftServer server) {
		ServerLevel transitLevel = server.getLevel(ORBITAL_TRANSIT_KEY);
		if (transitLevel == null) {
			return;
		}
		OrbitalTransitState state = OrbitalTransitState.get(server);
		Set<OrbitalTransitState.TransitSession> activeSessions = Collections.newSetFromMap(new IdentityHashMap<>());
		for (ServerPlayer player : transitLevel.players().stream().toList()) {
			OrbitalTransitState.TransitSession session = state.getSession(player.getUUID());
			if (session == null) {
				continue;
			}
			activeSessions.add(session);
			// Keep every crew member safely inside their pressurized panoramic cabin bounds
			BlockPos origin = OrbitalShipCabinBuilder.cabinOrigin(session.slotIndex);
			if (player.getY() < origin.getY() - 2 || Math.abs(player.getX() - origin.getX()) > 12 || Math.abs(player.getZ()) > 14) {
				int seatIdx = Math.max(0, session.crewIds.indexOf(player.getUUID()));
				BlockPos safe = OrbitalShipCabinBuilder.crewSpawnPos(session.slotIndex, seatIdx);
				player.teleportTo(safe.getX() + 0.5, safe.getY() + 0.1, safe.getZ() + 0.5);
			}
		}

		// Tick each shared TransitSession ONCE per tick regardless of crew count!
		for (OrbitalTransitState.TransitSession session : activeSessions) {
			session.elapsedTicks++;

			if (session.reentryActive) {
				session.reentryTicks++;
				float entryProg = Math.min(1.0f, session.reentryTicks / (float) REENTRY_DURATION_TICKS);
				session.fuelUnits = Math.max(0, session.startFuel - Math.round(session.plannedFuelBurn * (0.90f + 0.10f * entryProg)));
				if (session.reentryTicks >= REENTRY_DURATION_TICKS) {
					completeTransit(server, transitLevel, state, session);
					continue;
				}
			} else if (session.vantageMode != StellarVantageMode.NONE) {
				if (session.vantageWarpTicks < VANTAGE_WARP_DURATION_TICKS) {
					session.vantageWarpTicks++;
					if (session.vantageWarpTicks == VANTAGE_WARP_DURATION_TICKS) {
						state.setDirty();
						Component arrMsg = Component.translatable(
							session.vantageMode == StellarVantageMode.DEEP_VOID_VANTAGE
								? "message.galacticpurpose.stellar_vantage_void"
								: "message.galacticpurpose.stellar_vantage_earth"
						).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
						forEachCrew(server, session, member -> {
							syncPlayer(member);
							ServerPlayNetworking.send(member, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE, 0.64f, 1.15f));
							member.displayClientMessage(arrMsg, false);
						});
					}
				}
				session.elapsedTicks = session.vantageWarpTicks;
			} else {
				float cruiseProg = Math.min(1.0f, session.elapsedTicks / (float) CRUISE_DURATION_TICKS);
				session.fuelUnits = Math.max(0, session.startFuel - Math.round(session.plannedFuelBurn * 0.90f * cruiseProg));
				// Guided narrative flight milestones & incremental chunk corridor pre-warming
				if (session.elapsedTicks >= CRUISE_DURATION_TICKS - 140 && session.elapsedTicks <= CRUISE_DURATION_TICKS) {
					int step = session.elapsedTicks - (CRUISE_DURATION_TICKS - 140);
					if (step % 4 == 0) {
						warmSingleCorridorChunk(server, session, step / 4);
					}
				}
				if (session.elapsedTicks == 150) {
					Component phase2 = (session.returning
						? Component.translatable("message.galacticpurpose.cruise_return_phase2")
						: Component.translatable("message.galacticpurpose.cruise_outbound_phase2", Component.translatable(session.route.translationKey())))
						.copy().withStyle(ChatFormatting.AQUA);
					forEachCrew(server, session, member -> member.displayClientMessage(phase2, false));
				} else if (session.elapsedTicks == 430) {
					Component phase3 = (session.returning
						? Component.translatable("message.galacticpurpose.cruise_return_phase3")
						: Component.translatable("message.galacticpurpose.cruise_outbound_phase3", Component.translatable(session.route.translationKey())))
						.copy().withStyle(ChatFormatting.GOLD);
					forEachCrew(server, session, member -> member.displayClientMessage(phase3, false));
				} else if (session.elapsedTicks == CRUISE_DURATION_TICKS) {
					Component ready = (session.returning
						? Component.translatable("message.galacticpurpose.helm_hint_return")
						: Component.translatable("message.galacticpurpose.helm_hint_land"))
						.copy().withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
					forEachCrew(server, session, member -> {
						syncPlayer(member);
						ServerPlayNetworking.send(member, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE, 0.62f, 1.15f));
						member.displayClientMessage(ready, false);
					});
				} else if (session.elapsedTicks > CRUISE_DURATION_TICKS && session.elapsedTicks % 160 == 0) {
					Component hint = (session.returning
						? Component.translatable("message.galacticpurpose.helm_hint_return")
						: Component.translatable("message.galacticpurpose.helm_hint_land"))
						.copy().withStyle(ChatFormatting.YELLOW);
					forEachCrew(server, session, member -> member.displayClientMessage(hint, true));
				}
			}

			// Sync every 2 ticks (or every tick during re-entry plunge) for every crew member!
			if (server.getTickCount() % 2 == 0 || session.reentryActive) {
				forEachCrew(server, session, OrbitalTransitManager::syncPlayer);
			}
		}
	}

	private static void completeTransit(
		MinecraftServer server,
		ServerLevel transitLevel,
		OrbitalTransitState state,
		OrbitalTransitState.TransitSession session
	) {
		List<ServerPlayer> crew = resolveOnlineCrew(server, session);
		BlockPos lockerPos = OrbitalShipCabinBuilder.cargoLockerPos(session.slotIndex);
		BlockEntity be = transitLevel.getBlockEntity(lockerPos);
		if (be instanceof StarshipCargoLockerBlockEntity locker) {
			session.cargoTag = locker.exportCargoTag(server.registryAccess());
		}
		persistBridgeConsole(transitLevel, state, session.playerId, session.slotIndex, server);

		state.removeSession(session);
		for (ServerPlayer member : crew) {
			member.stopRiding();
			com.galacticpurpose.exoplanet.ExoplanetHazardTicker.clearExoplanetGravity(member);
			ServerPlayNetworking.send(member, OrbitalTransitSyncPayload.inactive());
		}
		if (crew.isEmpty()) {
			return;
		}

		if (!session.returning) {
			ServerLevel destLevel = server.getLevel(ResourceKey.create(Registries.DIMENSION, session.route.dimensionId()));
			if (destLevel == null) {
				destLevel = server.overworld();
			}
			ExoplanetLandmarkBuilder.ensureLandmarkBuilt(destLevel, session.route);
			StarshipLandingCalculator.LandingSite site =
				StarshipLandingCalculator.findNaturalLandingSite(destLevel, session.route);

			double startY = Math.min(destLevel.getMaxBuildHeight() - 10, site.y() + 118.0);
			InterstellarShipEntity ship = InterstellarShipEntity.spawnForAutoDescent(
				destLevel,
				site.x() + 0.5, startY, site.z() + 0.5,
				site.y(), site.hydroPontoon(),
				session.fuelUnits, session.energyStored,
				session.cargoTag, server.registryAccess(),
				session.originDimId, session.originCorePos
			);
			for (ServerPlayer member : crew) {
				member.setPortalCooldown(100);
				member.teleportTo(destLevel, site.x() + 0.5, startY, site.z() + 148.5, 180.0f, 14.0f);
				member.startRiding(ship, true);
				ServerPlayNetworking.send(member, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE, 0.62f, 0.90f));
				if (session.route == ExoplanetRoute.SANCTUARY
					&& WormholeReturnState.get(destLevel).markSanctuaryArrived(member.getUUID())) {
					member.getInventory().placeItemBackInInventory(new ItemStack(ModItems.EXPEDITION_LOG_4));
					member.displayClientMessage(
						Component.translatable("message.galacticpurpose.sanctuary_victory")
							.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
						false
					);
				}
			}
		} else {
			boolean landingEarth = session.vantageMode == StellarVantageMode.EARTH_ORBIT_GENESIS && session.landOnEarth;
			ServerLevel originLevel;
			int tx;
			int tz;
			if (landingEarth) {
				originLevel = server.overworld();
				BlockPos earthAnchor = state.getDimensionLaunchAnchor(Level.OVERWORLD.location());
				boolean launchedFromOverworld = session.originDimId != null
					&& session.originDimId.equals(Level.OVERWORLD.location())
					&& session.originCorePos != null;
				if (launchedFromOverworld) {
					tx = session.originCorePos.getX();
					tz = session.originCorePos.getZ();
				} else if (earthAnchor != null) {
					tx = earthAnchor.getX();
					tz = earthAnchor.getZ();
				} else {
					BlockPos spawn = originLevel.getSharedSpawnPos();
					tx = spawn.getX();
					tz = spawn.getZ();
				}
			} else {
				originLevel = session.originDimId != null
					? server.getLevel(ResourceKey.create(Registries.DIMENSION, session.originDimId))
					: null;
				if (originLevel == null) {
					originLevel = server.overworld();
				}
				BlockPos savedAnchor = state.getDimensionLaunchAnchor(originLevel.dimension().location());
				if (session.originCorePos != null) {
					tx = session.vantageMode != StellarVantageMode.NONE
						? session.originCorePos.getX()
						: session.originCorePos.getX() + 28;
					tz = session.originCorePos.getZ();
				} else if (savedAnchor != null) {
					tx = savedAnchor.getX();
					tz = savedAnchor.getZ();
				} else {
					BlockPos spawn = originLevel.getSharedSpawnPos();
					tx = spawn.getX();
					tz = spawn.getZ();
				}
			}

			boolean emergeFromWormhole = !landingEarth
				&& session.vantageMode == StellarVantageMode.NONE
				&& session.originCorePos != null;

			InterstellarShipEntity ship;
			double tpX;
			double tpY;
			double tpZ;
			float tpYaw;
			float tpPitch;
			if (emergeFromWormhole) {
				// Emerge STRAIGHT OUT of the Origin Colossal Wormhole sphere and glide onto an unoccupied apron spot!
				BlockPos corePos = session.originCorePos;
				StarshipLandingCalculator.LandingSite apronSite =
					StarshipLandingCalculator.findDeconflictedLandingSite(originLevel, corePos.getX() + 34, corePos.getZ(), true);
				double exitStartY = Math.max(apronSite.y() + 4.0, corePos.getY() + 0.5);
				tpX = corePos.getX() + 10.0;
				tpY = exitStartY;
				tpZ = corePos.getZ() + 0.5;
				tpYaw = -90.0f;
				tpPitch = 4.0f;
				ship = InterstellarShipEntity.spawnForWormholeExit(
					originLevel,
					corePos,
					apronSite.x() + 0.5, apronSite.y(), apronSite.z() + 0.5,
					session.fuelUnits, session.energyStored,
					session.cargoTag, server.registryAccess(),
					session.originDimId
				);
			} else {
				StarshipLandingCalculator.LandingSite site =
					StarshipLandingCalculator.findDeconflictedLandingSite(originLevel, tx, tz, true);
				double startY = Math.min(originLevel.getMaxBuildHeight() - 10, site.y() + 118.0);
				tpX = site.x() + 0.5;
				tpY = startY;
				tpZ = site.z() + 148.5;
				tpYaw = 180.0f;
				tpPitch = 14.0f;
				ship = InterstellarShipEntity.spawnForAutoDescent(
					originLevel,
					site.x() + 0.5, startY, site.z() + 0.5,
					site.y(), site.hydroPontoon(),
					session.fuelUnits, session.energyStored,
					session.cargoTag, server.registryAccess(),
					session.originDimId, session.originCorePos
				);
			}
			Component homeMsg = Component.translatable("message.galacticpurpose.orbital_returned_home")
				.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
			for (ServerPlayer member : crew) {
				member.setPortalCooldown(100);
				member.teleportTo(originLevel, tpX, tpY, tpZ, tpYaw, tpPitch);
				member.startRiding(ship, true);
				ServerPlayNetworking.send(member, new ClientSoundEventPayload(ClientSoundEventPayload.EVENT_WORMHOLE_WARP, 0.72f, 1.0f));
				member.displayClientMessage(homeMsg, false);
			}
		}
	}

	private static void warmSingleCorridorChunk(MinecraftServer server, OrbitalTransitState.TransitSession session, int index) {
		if (index < 0 || index >= 35) {
			return;
		}
		int dx = (index % 5) - 2;
		int dz = (index / 5) - 1;
		if (!session.returning) {
			ServerLevel destLevel = server.getLevel(ResourceKey.create(Registries.DIMENSION, session.route.dimensionId()));
			if (destLevel == null) {
				destLevel = server.overworld();
			}
			if (!session.hasCachedTarget) {
				StarshipLandingCalculator.LandingSite site =
					StarshipLandingCalculator.findNaturalLandingSite(destLevel, session.route);
				session.cachedTargetX = site.x();
				session.cachedTargetZ = site.z();
				session.hasCachedTarget = true;
			}
			destLevel.getChunk((session.cachedTargetX >> 4) + dx, (session.cachedTargetZ >> 4) + dz);
		} else {
			ServerLevel originLevel = session.originDimId != null
				? server.getLevel(ResourceKey.create(Registries.DIMENSION, session.originDimId))
				: null;
			if (originLevel == null) {
				originLevel = server.overworld();
			}
			int tx = session.originCorePos != null ? session.originCorePos.getX() + 28 : originLevel.getSharedSpawnPos().getX();
			int tz = session.originCorePos != null ? session.originCorePos.getZ() : originLevel.getSharedSpawnPos().getZ();
			originLevel.getChunk((tx >> 4) + dx, (tz >> 4) + dz);
		}
	}

	public static void syncPlayer(ServerPlayer player) {
		if (!isInOrbitalTransit(player)) {
			ServerPlayNetworking.send(player, OrbitalTransitSyncPayload.inactive());
			return;
		}
		OrbitalTransitState.TransitSession session = OrbitalTransitState.get(player.server).getSession(player.getUUID());
		if (session == null) {
			ServerPlayNetworking.send(player, OrbitalTransitSyncPayload.inactive());
			return;
		}
		WormholeLinkCalculator.LinkStatus linkStatus = WormholeLinkRegistry.get(player.server)
			.queryLiveStatus(player.server, session.originDimId, session.originCorePos);
		boolean inVantage = session.vantageMode != StellarVantageMode.NONE;
		int dur = inVantage ? VANTAGE_WARP_DURATION_TICKS : CRUISE_DURATION_TICKS;
		int elapsed = inVantage ? Math.min(session.vantageWarpTicks, dur) : Math.min(session.elapsedTicks, dur);
		ServerPlayNetworking.send(
			player,
			new OrbitalTransitSyncPayload(
				true,
				session.returning,
				session.route.ordinal(),
				elapsed,
				dur,
				session.reentryActive,
				session.reentryTicks,
				REENTRY_DURATION_TICKS,
				linkStatus.ordinal(),
				session.fuelUnits,
				session.vantageMode.ordinal()
			)
		);
	}
}
