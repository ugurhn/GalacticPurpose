package com.galacticpurpose.client.sound;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.block.AetherReactorCoreBlock;
import com.galacticpurpose.block.AetherReactorCoreBlockEntity;
import com.galacticpurpose.block.WormholeCoreBlockEntity;
import com.galacticpurpose.entity.SingularityCollapseEntity;
import com.galacticpurpose.network.ClientSoundEventPayload;
import com.galacticpurpose.wormhole.WormholeState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Coordinates all client audio streams:
 * - Wide-range Wormhole Core cosmic resonance (55b Personal / 110b Colossal)
 * - Genuine NASA Public Domain OGG rocket launch / ascent / cabin / landing audio (ear-safe 0.22-0.88f)
 * - Calm sci-fi autopilot bridge chime, clean countdown pings, smooth relativistic warp glide, and soft hydraulics
 * - 8-second Singularity Detonation shockwave boom
 */
public final class ClientSoundController {
	private static final Set<Integer> DETONATED_ENTITY_IDS = new HashSet<>();
	private static final Map<Integer, SingularityCollapseSoundInstance> ACTIVE_COLLAPSE_SOUNDS = new HashMap<>();
	private static final Map<BlockPos, WormholeAmbienceSoundInstance> ACTIVE_WORMHOLE_SOUNDS = new HashMap<>();
	private static final Map<BlockPos, AetherReactorAmbienceSoundInstance> ACTIVE_REACTOR_SOUNDS = new HashMap<>();
	private static StarshipEngineSoundInstance activeEngineSound;
	private static SolarStormImpactSoundInstance activeStormSound;
	private static PlanetaryAmbienceSoundInstance activePlanetaryAmbience;
	private static int engineSwitchCooldownTicks = 0;
	private static Object lastWorldRef;

	private ClientSoundController() {
	}

	public static void handleSoundEvent(ClientSoundEventPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getSoundManager() == null) {
			return;
		}
		// Strictly cap one-shot relative UI/ship sounds <= 0.92f so headphones are NEVER clipped!
		float safeVol = Mth.clamp(payload.volume(), 0.20f, 0.92f);
		OneShotProceduralSoundInstance inst = switch (payload.eventId()) {
			case ClientSoundEventPayload.EVENT_COUNTDOWN_PING -> new OneShotProceduralSoundInstance(
				GalacticPurpose.id("starship_countdown_ping"),
				safeVol,
				payload.pitch(),
				() -> new ProceduralAudioStreams.CountdownTelemetryStream(false)
			);
			case ClientSoundEventPayload.EVENT_IGNITION_GO -> new OneShotProceduralSoundInstance(
				GalacticPurpose.id("starship_countdown_ping"),
				safeVol,
				payload.pitch(),
				() -> new ProceduralAudioStreams.CountdownTelemetryStream(true)
			);
			case ClientSoundEventPayload.EVENT_AUTOPILOT_ENGAGE -> new OneShotProceduralSoundInstance(
				GalacticPurpose.id("starship_autopilot_chime"),
				safeVol,
				payload.pitch(),
				ProceduralAudioStreams.AutopilotEngageChimeStream::new
			);
			case ClientSoundEventPayload.EVENT_WORMHOLE_WARP -> new OneShotProceduralSoundInstance(
				GalacticPurpose.id("wormhole_warp_transit"),
				safeVol,
				payload.pitch(),
				ProceduralAudioStreams.WormholeWarpTransitStream::new
			);
			case ClientSoundEventPayload.EVENT_HYDRAULIC_TOUCHDOWN -> new OneShotProceduralSoundInstance(
				GalacticPurpose.id("starship_touchdown_hydraulics"),
				safeVol,
				payload.pitch(),
				ProceduralAudioStreams.HydraulicTouchdownStream::new
			);
			case ClientSoundEventPayload.EVENT_ABORT_ALARM -> new OneShotProceduralSoundInstance(
				GalacticPurpose.id("starship_abort_alarm"),
				safeVol,
				payload.pitch(),
				ProceduralAudioStreams.AbortAlarmStream::new
			);
			case ClientSoundEventPayload.EVENT_STORM_WARNING -> {
				if (com.galacticpurpose.client.hud.ClientMarsState.isMagnetoShielded()) {
					yield null;
				}
				yield new OneShotProceduralSoundInstance(
					GalacticPurpose.id("solar_storm_alert"),
					safeVol,
					payload.pitch(),
					ProceduralAudioStreams.SolarStormAlertStream::new
				);
			}
			case ClientSoundEventPayload.EVENT_STORM_STRIKE -> {
				if (com.galacticpurpose.client.hud.ClientMarsState.isMagnetoShielded()) {
					yield null;
				}
				com.galacticpurpose.client.render.ClientCameraShake.addTrauma(0.65f);
				yield new OneShotProceduralSoundInstance(
					GalacticPurpose.id("solar_storm_impact"),
					safeVol,
					payload.pitch(),
					ProceduralAudioStreams.SolarStormStrikePulseStream::new
				);
			}
			default -> null;
		};
		if (inst != null) {
			mc.getSoundManager().play(inst);
		}
	}

	public static void trackWormholeCore(WormholeCoreBlockEntity core) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || core.isRemoved() || core.wormholeState() == WormholeState.IDLE) {
			return;
		}
		BlockPos pos = core.getBlockPos();
		WormholeAmbienceSoundInstance existing = ACTIVE_WORMHOLE_SOUNDS.get(pos);
		if (existing != null && !existing.isStopped()) {
			return;
		}
		double maxRange = WormholeAmbienceSoundInstance.maxAudibleRange(core.activeTier());
		double distSq = mc.player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
		if (distSq <= maxRange * maxRange) {
			// Keep at most ONE active streaming Wormhole Ambience source so OpenAL's 8-channel streaming pool never starves Engine audio!
			if (!ACTIVE_WORMHOLE_SOUNDS.isEmpty()) {
				BlockPos bestExisting = null;
				double bestDistSq = Double.MAX_VALUE;
				for (BlockPos existingPos : ACTIVE_WORMHOLE_SOUNDS.keySet()) {
					double ed = mc.player.distanceToSqr(existingPos.getX() + 0.5, existingPos.getY() + 0.5, existingPos.getZ() + 0.5);
					if (ed < bestDistSq) {
						bestDistSq = ed;
						bestExisting = existingPos;
					}
				}
				if (bestExisting != null && bestDistSq <= distSq * 1.15) {
					return;
				}
				for (WormholeAmbienceSoundInstance old : ACTIVE_WORMHOLE_SOUNDS.values()) {
					mc.getSoundManager().stop(old);
				}
				ACTIVE_WORMHOLE_SOUNDS.clear();
			}
			WormholeAmbienceSoundInstance inst = new WormholeAmbienceSoundInstance(pos);
			ACTIVE_WORMHOLE_SOUNDS.put(pos.immutable(), inst);
			mc.getSoundManager().play(inst);
		}
	}

	public static void trackAetherReactor(AetherReactorCoreBlockEntity core) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || core.isRemoved()) {
			return;
		}
		var state = mc.level.getBlockState(core.getBlockPos());
		boolean activeOrDeployed = state.getOptionalValue(AetherReactorCoreBlock.LIT).orElse(false)
			|| state.getOptionalValue(AetherReactorCoreBlock.DEPLOYED).orElse(false);
		if (!activeOrDeployed) {
			return;
		}
		BlockPos pos = core.getBlockPos();
		AetherReactorAmbienceSoundInstance existing = ACTIVE_REACTOR_SOUNDS.get(pos);
		if (existing != null && !existing.isStopped()) {
			return;
		}
		double maxR = AetherReactorAmbienceSoundInstance.MAX_AUDIBLE_RANGE;
		double distSq = mc.player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
		if (distSq <= maxR * maxR && ACTIVE_REACTOR_SOUNDS.isEmpty()) {
			AetherReactorAmbienceSoundInstance inst = new AetherReactorAmbienceSoundInstance(pos);
			ACTIVE_REACTOR_SOUNDS.put(pos.immutable(), inst);
			mc.getSoundManager().play(inst);
		}
	}

	public static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			reset();
			lastWorldRef = null;
			return;
		}
		if (mc.level != lastWorldRef) {
			lastWorldRef = mc.level;
			if (activeEngineSound != null) {
				mc.getSoundManager().stop(activeEngineSound);
				activeEngineSound = null;
			}
		}

		Iterator<Map.Entry<BlockPos, WormholeAmbienceSoundInstance>> it = ACTIVE_WORMHOLE_SOUNDS.entrySet().iterator();
		while (it.hasNext()) {
			WormholeAmbienceSoundInstance inst = it.next().getValue();
			if (inst.isStopped() || !mc.getSoundManager().isActive(inst)) {
				it.remove();
			}
		}

		Iterator<Map.Entry<BlockPos, AetherReactorAmbienceSoundInstance>> rit = ACTIVE_REACTOR_SOUNDS.entrySet().iterator();
		while (rit.hasNext()) {
			AetherReactorAmbienceSoundInstance inst = rit.next().getValue();
			if (inst.isStopped() || !mc.getSoundManager().isActive(inst)) {
				rit.remove();
			}
		}

		AABB box = mc.player.getBoundingBox().inflate(380.0);
		Set<Integer> seenIds = new HashSet<>();
		for (SingularityCollapseEntity collapse : mc.level.getEntitiesOfClass(SingularityCollapseEntity.class, box)) {
			int id = collapse.getId();
			seenIds.add(id);

			if (!collapse.isDetonating()) {
				SingularityCollapseSoundInstance siren = ACTIVE_COLLAPSE_SOUNDS.get(id);
				if (siren == null || siren.isStopped() || !mc.getSoundManager().isActive(siren)) {
					SingularityCollapseSoundInstance nextSiren = new SingularityCollapseSoundInstance(collapse);
					ACTIVE_COLLAPSE_SOUNDS.put(id, nextSiren);
					mc.getSoundManager().play(nextSiren);
				}
			} else if (DETONATED_ENTITY_IDS.add(id)) {
				SingularityCollapseSoundInstance oldSiren = ACTIVE_COLLAPSE_SOUNDS.remove(id);
				if (oldSiren != null) {
					mc.getSoundManager().stop(oldSiren);
				}
				com.galacticpurpose.client.render.ClientCameraShake.addTrauma(0.95f);
				double dist = Math.sqrt(mc.player.distanceToSqr(collapse.getX(), collapse.getY(), collapse.getZ()));
				float vol = Mth.clamp((float) (1.25 - dist / 240.0), 0.35f, 1.25f);
				mc.getSoundManager().play(
					new SingularityDetonationSoundInstance(collapse.getX(), collapse.getY(), collapse.getZ(), vol)
				);
			}
		}
		DETONATED_ENTITY_IDS.retainAll(seenIds);
		ACTIVE_COLLAPSE_SOUNDS.entrySet().removeIf(e -> !seenIds.contains(e.getKey()) || e.getValue().isStopped());

		if (engineSwitchCooldownTicks > 0) {
			engineSwitchCooldownTicks--;
		}
		StarshipEngineSoundInstance.Profile want = StarshipEngineSoundInstance.desiredProfile(mc);
		if (want != null) {
			boolean profileMismatch = activeEngineSound != null && activeEngineSound.profile() != want;
			if (profileMismatch) {
				mc.getSoundManager().stop(activeEngineSound);
				activeEngineSound = null;
				engineSwitchCooldownTicks = 1;
				return;
			}
			boolean needNew = activeEngineSound == null
				|| activeEngineSound.isStopped()
				|| !mc.getSoundManager().isActive(activeEngineSound);
			if (needNew && engineSwitchCooldownTicks <= 0) {
				if (activeEngineSound != null) {
					mc.getSoundManager().stop(activeEngineSound);
				}
				activeEngineSound = new StarshipEngineSoundInstance(want);
				mc.getSoundManager().play(activeEngineSound);
				engineSwitchCooldownTicks = 2;
			}
		} else if (activeEngineSound != null) {
			mc.getSoundManager().stop(activeEngineSound);
			activeEngineSound = null;
			engineSwitchCooldownTicks = 0;
		}

		boolean stormActive = com.galacticpurpose.client.hud.ClientMarsState.isActiveInDimension()
			&& com.galacticpurpose.client.hud.ClientMarsState.isRedGiantActive()
			&& !com.galacticpurpose.client.hud.ClientMarsState.isMagnetoShielded()
			&& com.galacticpurpose.client.hud.ClientMarsState.getStormPhase() == com.galacticpurpose.terraforming.SolarStormPhase.ACTIVE;
		if (stormActive) {
			if (activeStormSound == null || activeStormSound.isStopped() || !mc.getSoundManager().isActive(activeStormSound)) {
				activeStormSound = new SolarStormImpactSoundInstance();
				mc.getSoundManager().play(activeStormSound);
			}
		} else if (activeStormSound != null) {
			mc.getSoundManager().stop(activeStormSound);
			activeStormSound = null;
		}

		int wantAmbProfile = PlanetaryAmbienceSoundInstance.resolveProfileForDimension(mc.level.dimension().location());
		if (wantAmbProfile >= 0 && !stormActive) {
			if (activePlanetaryAmbience == null
				|| activePlanetaryAmbience.profile() != wantAmbProfile
				|| activePlanetaryAmbience.isStopped()
				|| !mc.getSoundManager().isActive(activePlanetaryAmbience)) {
				if (activePlanetaryAmbience != null) {
					mc.getSoundManager().stop(activePlanetaryAmbience);
				}
				activePlanetaryAmbience = new PlanetaryAmbienceSoundInstance(wantAmbProfile);
				mc.getSoundManager().play(activePlanetaryAmbience);
			}
		} else if (activePlanetaryAmbience != null) {
			mc.getSoundManager().stop(activePlanetaryAmbience);
			activePlanetaryAmbience = null;
		}
	}

	public static void reset() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.getSoundManager() != null) {
			for (WormholeAmbienceSoundInstance inst : ACTIVE_WORMHOLE_SOUNDS.values()) {
				mc.getSoundManager().stop(inst);
			}
			for (AetherReactorAmbienceSoundInstance inst : ACTIVE_REACTOR_SOUNDS.values()) {
				mc.getSoundManager().stop(inst);
			}
			for (SingularityCollapseSoundInstance inst : ACTIVE_COLLAPSE_SOUNDS.values()) {
				mc.getSoundManager().stop(inst);
			}
			if (activeEngineSound != null) {
				mc.getSoundManager().stop(activeEngineSound);
			}
			if (activeStormSound != null) {
				mc.getSoundManager().stop(activeStormSound);
			}
			if (activePlanetaryAmbience != null) {
				mc.getSoundManager().stop(activePlanetaryAmbience);
			}
		}
		activeEngineSound = null;
		activeStormSound = null;
		activePlanetaryAmbience = null;
		ACTIVE_WORMHOLE_SOUNDS.clear();
		ACTIVE_REACTOR_SOUNDS.clear();
		ACTIVE_COLLAPSE_SOUNDS.clear();
		DETONATED_ENTITY_IDS.clear();
	}
}
