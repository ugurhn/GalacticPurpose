package com.galacticpurpose.client.sound;

import com.galacticpurpose.GalacticPurpose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.concurrent.CompletableFuture;

/**
 * Subtle dimension-adaptive atmospheric soundscape for Mars and all 4 Erebus exoplanets.
 */
public final class PlanetaryAmbienceSoundInstance extends AbstractTickableSoundInstance {
	private static final SoundEvent SOUND_EVENT =
		SoundEvent.createVariableRangeEvent(GalacticPurpose.id("planetary_ambience"));
	private final int profile;

	public PlanetaryAmbienceSoundInstance(int profile) {
		super(SOUND_EVENT, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
		this.profile = profile;
		this.looping = true;
		this.delay = 0;
		this.attenuation = Attenuation.NONE;
		this.relative = true;
		this.volume = 0.16f;
		this.pitch = 1.0f;
	}

	public int profile() {
		return this.profile;
	}

	public static int resolveProfileForDimension(ResourceLocation dimId) {
		if (dimId == null) {
			return -1;
		}
		String path = dimId.getPath();
		if (path.contains("mars")) return 0;
		if (path.equals("hephaestus_iv")) return 1;
		if (path.equals("pelagia_9")) return 2;
		if (path.equals("nyx_0")) return 3;
		if (path.equals("sanctuary")) return 4;
		return -1;
	}

	@Override
	public CompletableFuture<AudioStream> getAudioStream(
		SoundBufferLibrary loader, ResourceLocation id, boolean repeatInstantly
	) {
		return CompletableFuture.completedFuture(new ProceduralAudioStreams.PlanetaryAmbienceStream(this.profile));
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) {
			this.stop();
			return;
		}
		if (resolveProfileForDimension(mc.level.dimension().location()) != this.profile) {
			this.stop();
			return;
		}
		// Gently muffle exterior atmospheric wind while riding inside a sealed Horizon Lander
		boolean inShip = mc.player.getVehicle() instanceof com.galacticpurpose.entity.InterstellarShipEntity;
		this.volume = inShip ? 0.06f : 0.19f;
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}
}
