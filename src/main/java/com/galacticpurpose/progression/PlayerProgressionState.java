package com.galacticpurpose.progression;

import com.galacticpurpose.compat.SpaceCompatManager;
import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.item.CoordinateCardItem;
import com.galacticpurpose.item.LeadArmorItem;
import com.galacticpurpose.item.ThermalArmorItem;
import com.galacticpurpose.network.ProgressionSyncPayload;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.stellar.StellarEngineeringState;
import com.galacticpurpose.stellar.StellarStage;
import com.galacticpurpose.terraforming.MarsTerraformingState;
import com.galacticpurpose.terraforming.RadiationShelterChecker;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent server-side tracker for each player's Galactic Purpose story milestones.
 * Synced to clients via {@link ProgressionSyncPayload} whenever a milestone unlocks or the player joins.
 */
public final class PlayerProgressionState extends SavedData {
	private static final String DATA_NAME = "galacticpurpose_player_progression";
	private static final String TAG_PLAYERS = "PlayerFlags";
	private static final String TAG_SHARED = "SharedFlags";

	public static final Factory<PlayerProgressionState> FACTORY = new Factory<>(
		PlayerProgressionState::new,
		PlayerProgressionState::load,
		null
	);

	// World-wide shared co-op progression bitmask so multiplayer teams advance together seamlessly!
	private int sharedFlags = 0;

	public static void registerEvents() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.getPlayer();
			refreshAndSync(player, true);
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) ->
			refreshAndSync(player, true));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 40 != 0) {
				return;
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				refreshAndSync(player, false);
			}
		});
	}

	public static PlayerProgressionState get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
	}

	public int getSharedFlags() {
		return this.sharedFlags;
	}

	public int getFlags(UUID playerId) {
		return this.sharedFlags;
	}

	public boolean grantFlag(UUID playerId, int bitMask) {
		int oldFlags = this.sharedFlags;
		int newFlags = oldFlags | bitMask;
		if (newFlags != oldFlags) {
			this.sharedFlags = newFlags;
			this.setDirty();
			return true;
		}
		return false;
	}

	private static void broadcastAll(MinecraftServer server, int flags) {
		if (server == null) {
			return;
		}
		ProgressionSyncPayload payload = new ProgressionSyncPayload(flags);
		for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(sp, payload);
		}
	}

	public static void grant(ServerPlayer player, int bitMask) {
		if (player == null || player.getServer() == null) {
			return;
		}
		PlayerProgressionState state = get(player.getServer());
		if (state.grantFlag(player.getUUID(), bitMask)) {
			broadcastAll(player.getServer(), state.sharedFlags);
		}
	}

	public static void grantServer(MinecraftServer server, int bitMask) {
		if (server == null) {
			return;
		}
		PlayerProgressionState state = get(server);
		if (state.grantFlag(null, bitMask)) {
			broadcastAll(server, state.sharedFlags);
		}
	}

	public static void grantNearby(ServerLevel level, Vec3 center, double radius, int bitMask) {
		if (level == null || level.getServer() == null) {
			return;
		}
		grantServer(level.getServer(), bitMask);
	}

	public static void refreshAndSync(ServerPlayer player, boolean forceSync) {
		if (player == null || player.getServer() == null) {
			return;
		}
		PlayerProgressionState state = get(player.getServer());
		int discovered = scanPlayerProgress(player);
		boolean changed = state.grantFlag(player.getUUID(), discovered);
		if (changed) {
			broadcastAll(player.getServer(), state.sharedFlags);
		} else if (forceSync) {
			ServerPlayNetworking.send(player, new ProgressionSyncPayload(state.sharedFlags));
		}
	}

	private static int scanPlayerProgress(ServerPlayer player) {
		int bits = 0;
		ServerLevel level = player.serverLevel();

		if (player.getVehicle() instanceof InterstellarShipEntity) {
			bits |= MissionProgress.BIT_SHIP_BUILT;
		}

		// Dimension & global progression milestones
		if (SpaceCompatManager.get().isMars(level)) {
			bits |= MissionProgress.BIT_MARS_VISITED | MissionProgress.BIT_SHIP_BUILT;
			MarsTerraformingState mars = MarsTerraformingState.get(level);
			if (mars.isRedGiantActive() || mars.snapshot().breathable()) {
				bits |= MissionProgress.BIT_MARS_TERRAFORMED;
			}
			BlockPos eyePos = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
			if (RadiationShelterChecker.isPositionShielded(level, eyePos)) {
				bits |= MissionProgress.BIT_SHELTER_OR_LEAD_SUIT;
			}
		}

		ExoplanetRoute exoRoute = ExoplanetRoute.fromDimensionId(level.dimension().location());
		if (exoRoute != null) {
			bits |= MissionProgress.BIT_WORMHOLE_OPENED | MissionProgress.BIT_TELESCOPE_SCANNED | MissionProgress.BIT_MARS_VISITED;
			if (exoRoute == ExoplanetRoute.SANCTUARY) {
				bits |= MissionProgress.BIT_SANCTUARY_VISITED | MissionProgress.BIT_QUANTUM_CORE;
			}
		}

		StellarStage stage = StellarEngineeringState.get(player.getServer()).stage();
		if (stage == StellarStage.VOID_TRANSIT_LOCKED) {
			bits |= MissionProgress.BIT_BOSS_COLOSSUS | MissionProgress.BIT_SANCTUARY_VISITED;
		} else if (stage == StellarStage.SOLAR_VOIDED_DARKNESS) {
			bits |= MissionProgress.BIT_BOSS_COLOSSUS | MissionProgress.BIT_SUN_EXILED;
		} else if (stage == StellarStage.NEW_STAR_IGNITED) {
			bits |= MissionProgress.BIT_BOSS_COLOSSUS | MissionProgress.BIT_SUN_EXILED | MissionProgress.BIT_NEW_STAR_IGNITED;
		} else if (stage == StellarStage.EARTH_SELF_SUSTAINING) {
			bits |= MissionProgress.BIT_BOSS_COLOSSUS | MissionProgress.BIT_SUN_EXILED
				| MissionProgress.BIT_NEW_STAR_IGNITED | MissionProgress.BIT_EARTH_RESTORED;
		}

		// Equipment & inventory check
		if (ThermalArmorItem.hasFullSuit(player)) {
			bits |= MissionProgress.BIT_THERMAL_SUIT;
		}
		if (LeadArmorItem.hasFullSuit(player)) {
			bits |= MissionProgress.BIT_SHELTER_OR_LEAD_SUIT;
		}

		int leadConcreteCount = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			if (stack.is(ModItems.RAW_LEAD) || stack.is(ModItems.LEAD_INGOT)) {
				bits |= MissionProgress.BIT_LEAD_FOUND;
			} else if (stack.is(ModBlocks.LEAD_CONCRETE.asItem())) {
				bits |= MissionProgress.BIT_LEAD_FOUND;
				leadConcreteCount += stack.getCount();
			} else if (stack.getItem() instanceof ThermalArmorItem) {
				bits |= MissionProgress.BIT_THERMAL_SUIT;
			} else if (stack.getItem() instanceof LeadArmorItem) {
				bits |= MissionProgress.BIT_SHELTER_OR_LEAD_SUIT;
			} else if (stack.is(ModItems.STARSHIP_BLUEPRINT)) {
				bits |= MissionProgress.BIT_SHIP_BUILT;
			} else if (stack.getItem() instanceof CoordinateCardItem) {
				bits |= MissionProgress.BIT_TELESCOPE_SCANNED;
			} else if (stack.is(ModItems.FUSION_CORE)) {
				bits |= MissionProgress.BIT_BOSS_IGNIS;
			} else if (stack.is(ModItems.BIO_STABILIZER)) {
				bits |= MissionProgress.BIT_BOSS_CHARYBDIS;
			} else if (stack.is(ModItems.SINGULARITY_LENS)) {
				bits |= MissionProgress.BIT_BOSS_ORPHEUS;
			} else if (stack.is(ModItems.QUANTUM_CORE)) {
				bits |= MissionProgress.BIT_QUANTUM_CORE;
			} else if (stack.is(ModItems.STELLAR_SINGULARITY_MATRIX)) {
				bits |= MissionProgress.BIT_BOSS_COLOSSUS;
			} else if (stack.is(ModBlocks.AETHER_REACTOR_CORE.asItem())) {
				bits |= MissionProgress.BIT_AETHER_REACTOR;
			}
		}
		if (leadConcreteCount >= 16) {
			bits |= MissionProgress.BIT_SHELTER_OR_LEAD_SUIT;
		}
		return bits;
	}

	private static PlayerProgressionState load(CompoundTag tag, HolderLookup.Provider registries) {
		PlayerProgressionState state = new PlayerProgressionState();
		int merged = tag.getInt(TAG_SHARED);
		// Seamlessly migrate legacy per-player saves into the shared co-op team bitmask!
		CompoundTag players = tag.getCompound(TAG_PLAYERS);
		for (String key : players.getAllKeys()) {
			merged |= players.getInt(key);
		}
		state.sharedFlags = merged;
		return state;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putInt(TAG_SHARED, this.sharedFlags);
		return tag;
	}
}
