package com.galacticpurpose.stellar;

import com.galacticpurpose.climate.OverworldHazardTicker;
import com.galacticpurpose.network.ClientSoundEventPayload;
import com.galacticpurpose.network.StellarSyncPayload;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.ship.OrbitalTransitManager;
import com.galacticpurpose.terraforming.MarsTerraformingState;
import net.minecraft.world.item.ItemStack;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Persistent Overworld SavedData storing the galaxy's Stellar Engineering timeline:
 * DYING_RED_GIANT -> VOID_TRANSIT_LOCKED -> SOLAR_VOIDED_DARKNESS -> NEW_STAR_IGNITED -> EARTH_SELF_SUSTAINING.
 */
public final class StellarEngineeringState extends SavedData {
	private static final String DATA_NAME = "galacticpurpose_stellar_engineering";
	private static final String TAG_STAGE = "StellarStage";
	private static final String TAG_SPECTRUM = "NewStarSpectrum";
	private static final String TAG_LOCKED = "Stage1TargetLocked";
	private static final String TAG_EVENT_ACTIVE = "EventActive";
	private static final String TAG_EVENT_KIND = "EventKind";
	private static final String TAG_EVENT_TICKS = "EventTicks";
	private static final String TAG_EARTH_RESTORATION = "EarthRestorationPoints";

	public static final Factory<StellarEngineeringState> FACTORY = new Factory<>(
		StellarEngineeringState::new,
		StellarEngineeringState::load,
		null
	);

	private StellarStage stage = StellarStage.DYING_RED_GIANT;
	private NewStarSpectrum selectedSpectrum = NewStarSpectrum.GOLDEN_MAIN_SEQUENCE;
	private boolean stage1TargetLocked = false;
	private boolean eventActive = false;
	private int eventKind = StellarEngineeringCalculator.EVENT_NONE;
	private int eventTicks = 0;
	private double earthRestorationPoints = 0.0;

	public static StellarEngineeringState get(MinecraftServer server) {
		return get(server.overworld());
	}

	public static StellarEngineeringState get(ServerLevel overworld) {
		return overworld.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
	}

	private static StellarEngineeringState load(CompoundTag tag, HolderLookup.Provider registries) {
		StellarEngineeringState state = new StellarEngineeringState();
		state.stage = StellarStage.byOrdinal(tag.getInt(TAG_STAGE));
		state.selectedSpectrum = NewStarSpectrum.byOrdinal(tag.getInt(TAG_SPECTRUM));
		state.stage1TargetLocked = tag.getBoolean(TAG_LOCKED);
		state.eventActive = tag.getBoolean(TAG_EVENT_ACTIVE);
		state.eventKind = tag.getInt(TAG_EVENT_KIND);
		state.eventTicks = tag.getInt(TAG_EVENT_TICKS);
		state.earthRestorationPoints = tag.getDouble(TAG_EARTH_RESTORATION);
		return state;
	}

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putInt(TAG_STAGE, this.stage.ordinal());
		tag.putInt(TAG_SPECTRUM, this.selectedSpectrum.ordinal());
		tag.putBoolean(TAG_LOCKED, this.stage1TargetLocked);
		tag.putBoolean(TAG_EVENT_ACTIVE, this.eventActive);
		tag.putInt(TAG_EVENT_KIND, this.eventKind);
		tag.putInt(TAG_EVENT_TICKS, this.eventTicks);
		tag.putDouble(TAG_EARTH_RESTORATION, this.earthRestorationPoints);
		return tag;
	}

	public static void registerEvents() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
			syncPlayer(handler.getPlayer()));
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) ->
			syncPlayer(player));
		ServerTickEvents.END_SERVER_TICK.register(StellarEngineeringState::tickServer);
	}

	private static void tickServer(MinecraftServer server) {
		StellarEngineeringState state = get(server);
		if (state.eventActive) {
			state.advanceActiveEvent(server);
			broadcastAll(server);
		} else if (server.getTickCount() % 40 == 0) {
			broadcastAll(server);
		}
	}

	/**
	 * Advances any in-progress swallow or protostar-genesis sequence by one tick (callable from tests too).
	 */
	public void advanceActiveEvent(MinecraftServer server) {
		if (!this.eventActive) {
			return;
		}
		this.eventTicks++;
		int targetTicks = this.eventKind == StellarEngineeringCalculator.EVENT_SWALLOW
			? StellarEngineeringCalculator.SWALLOW_DURATION_TICKS
			: StellarEngineeringCalculator.GENESIS_DURATION_TICKS;

		if (server != null && this.eventTicks < targetTicks) {
			int detonateTick = (this.eventKind == StellarEngineeringCalculator.EVENT_SWALLOW)
				? Math.round(targetTicks * 0.72f)
				: Math.round(targetTicks * 0.58f);
			if (this.eventTicks == detonateTick) {
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					if (player.serverLevel().dimension().equals(OrbitalTransitManager.ORBITAL_TRANSIT_KEY)) {
						ServerPlayNetworking.send(player, new ClientSoundEventPayload(
							ClientSoundEventPayload.EVENT_WORMHOLE_WARP,
							0.90f,
							this.eventKind == StellarEngineeringCalculator.EVENT_SWALLOW ? 0.52f : 1.35f
						));
					}
				}
			} else if (this.eventTicks % 40 == 0) {
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					if (player.serverLevel().dimension().equals(OrbitalTransitManager.ORBITAL_TRANSIT_KEY)) {
						ServerPlayNetworking.send(player, new ClientSoundEventPayload(
							ClientSoundEventPayload.EVENT_WORMHOLE_WARP,
							0.45f,
							this.eventKind == StellarEngineeringCalculator.EVENT_SWALLOW ? 0.72f : 1.18f
						));
					}
				}
			}
		}

		if (this.eventTicks >= targetTicks) {
			completeEvent(server);
		} else {
			this.setDirty();
		}
	}

	private void completeEvent(MinecraftServer server) {
		int finishedKind = this.eventKind;
		this.eventActive = false;
		this.eventKind = StellarEngineeringCalculator.EVENT_NONE;
		this.eventTicks = 0;

		if (finishedKind == StellarEngineeringCalculator.EVENT_SWALLOW) {
			this.stage = StellarStage.SOLAR_VOIDED_DARKNESS;
			this.stage1TargetLocked = false;
			if (server != null) {
				announceAndSyncImmediate(
					server,
					Component.translatable("message.galacticpurpose.stellar_sun_voided")
						.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
					ClientSoundEventPayload.EVENT_WORMHOLE_WARP,
					0.68f
				);
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					if (!player.getInventory().contains(new ItemStack(ModItems.EXPEDITION_LOG_6))) {
						ItemStack log6 = new ItemStack(ModItems.EXPEDITION_LOG_6);
						if (!player.getInventory().add(log6)) {
							player.drop(log6, false);
						}
					}
				}
			}
		} else if (finishedKind == StellarEngineeringCalculator.EVENT_GENESIS) {
			this.stage = StellarStage.NEW_STAR_IGNITED;
			this.earthRestorationPoints = 0.0;
			if (server != null) {
				announceAndSyncImmediate(
					server,
					Component.translatable(
						"message.galacticpurpose.stellar_new_star_ignited",
						Component.translatable(this.selectedSpectrum.translationKey())
					).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
					ClientSoundEventPayload.EVENT_WORMHOLE_WARP,
					1.22f
				);
			}
		}
		this.setDirty();
		if (server != null) {
			broadcastAll(server);
		}
	}

	private static void announceAndSyncImmediate(
		MinecraftServer server,
		Component message,
		int soundEvent,
		float pitch
	) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			player.displayClientMessage(message, false);
			ServerPlayNetworking.send(player, new ClientSoundEventPayload(soundEvent, 0.85f, pitch));
			OverworldHazardTicker.syncPlayer(player);
			MarsTerraformingState.syncPlayer(player);
		}
	}

	public StellarStage stage() {
		return this.stage;
	}

	public NewStarSpectrum selectedSpectrum() {
		return this.selectedSpectrum;
	}

	public boolean isStage1TargetLocked() {
		return this.stage1TargetLocked;
	}

	public boolean isEventActive() {
		return this.eventActive;
	}

	public int eventKind() {
		return this.eventKind;
	}

	public int eventTicks() {
		return this.eventTicks;
	}

	public float eventProgress() {
		return StellarEngineeringCalculator.computeEventProgress(this.eventKind, this.eventTicks);
	}

	public double earthRestorationPoints() {
		return this.earthRestorationPoints;
	}

	public float earthRestorationProgress() {
		return StellarEngineeringCalculator.computeEarthRestorationProgress(this.earthRestorationPoints);
	}

	public void lockStage1Target(MinecraftServer server) {
		this.stage1TargetLocked = true;
		if (this.stage == StellarStage.DYING_RED_GIANT) {
			this.stage = StellarStage.VOID_TRANSIT_LOCKED;
		}
		this.setDirty();
		if (server != null) {
			broadcastAll(server);
		}
	}

	public void beginStage1Swallow(MinecraftServer server) {
		this.stage = StellarStage.VOID_TRANSIT_LOCKED;
		this.eventActive = true;
		this.eventKind = StellarEngineeringCalculator.EVENT_SWALLOW;
		this.eventTicks = 0;
		this.setDirty();
		if (server != null) {
			broadcastAll(server);
		}
	}

	public void cycleSpectrum(MinecraftServer server) {
		if (this.stage.hasNewStar() || (this.eventActive && this.eventKind == StellarEngineeringCalculator.EVENT_GENESIS)) {
			return;
		}
		this.selectedSpectrum = this.selectedSpectrum.next();
		this.setDirty();
		if (server != null) {
			broadcastAll(server);
		}
	}

	public void selectSpectrum(NewStarSpectrum spectrum, MinecraftServer server) {
		if (spectrum == null) {
			return;
		}
		this.selectedSpectrum = spectrum;
		this.setDirty();
		if (server != null) {
			broadcastAll(server);
		}
	}

	public void beginStage2Genesis(MinecraftServer server) {
		this.eventActive = true;
		this.eventKind = StellarEngineeringCalculator.EVENT_GENESIS;
		this.eventTicks = 0;
		this.setDirty();
		if (server != null) {
			broadcastAll(server);
		}
	}

	public boolean addRestorationPoints(double delta, MinecraftServer server) {
		if (this.stage != StellarStage.NEW_STAR_IGNITED || delta <= 0.0 || !Double.isFinite(delta)) {
			return false;
		}
		this.earthRestorationPoints = Math.min(
			StellarEngineeringCalculator.EARTH_RESTORATION_TARGET_POINTS,
			this.earthRestorationPoints + delta
		);
		boolean transitioned = false;
		if (this.earthRestorationPoints >= StellarEngineeringCalculator.EARTH_RESTORATION_TARGET_POINTS) {
			this.stage = StellarStage.EARTH_SELF_SUSTAINING;
			transitioned = true;
			if (server != null) {
				announceAndSyncImmediate(
					server,
					Component.translatable("message.galacticpurpose.earth_self_sustaining_achieved")
						.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
					ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE,
					1.15f
				);
			}
		}
		this.setDirty();
		if (server != null) {
			broadcastAll(server);
		}
		return transitioned;
	}

	public void forceStageForTesting(StellarStage targetStage, NewStarSpectrum spectrum, MinecraftServer server) {
		this.stage = targetStage;
		if (spectrum != null) {
			this.selectedSpectrum = spectrum;
		}
		this.stage1TargetLocked = targetStage == StellarStage.VOID_TRANSIT_LOCKED;
		this.eventActive = false;
		this.eventKind = StellarEngineeringCalculator.EVENT_NONE;
		this.eventTicks = 0;
		this.earthRestorationPoints = targetStage == StellarStage.EARTH_SELF_SUSTAINING
			? StellarEngineeringCalculator.EARTH_RESTORATION_TARGET_POINTS
			: 0.0;
		this.setDirty();
		if (server != null) {
			broadcastAll(server);
		}
	}

	public StellarSyncPayload toPayload() {
		return new StellarSyncPayload(
			this.stage.ordinal(),
			this.selectedSpectrum.ordinal(),
			this.stage1TargetLocked,
			this.eventActive,
			this.eventKind,
			eventProgress(),
			earthRestorationProgress()
		);
	}

	public static void syncPlayer(ServerPlayer player) {
		if (player == null || player.server == null) {
			return;
		}
		ServerPlayNetworking.send(player, get(player.server).toPayload());
	}

	public static void broadcastAll(MinecraftServer server) {
		if (server == null) {
			return;
		}
		StellarSyncPayload payload = get(server).toPayload();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ServerPlayNetworking.send(player, payload);
		}
	}
}
