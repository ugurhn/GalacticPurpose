package com.galacticpurpose.client.sound;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.block.AetherReactorCoreBlock;
import com.galacticpurpose.block.AetherReactorCoreBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.concurrent.CompletableFuture;

/**
 * Smooth magnetohydrodynamic plasma turbine hum for active 7x7x7 Ultimate Aether Reactors.
 */
public class AetherReactorAmbienceSoundInstance extends AbstractTickableSoundInstance {
	public static final double MAX_AUDIBLE_RANGE = 34.0;
	private static final SoundEvent SOUND_EVENT =
		SoundEvent.createVariableRangeEvent(GalacticPurpose.id("aether_reactor_ambience"));

	private final BlockPos corePos;

	public AetherReactorAmbienceSoundInstance(BlockPos corePos) {
		super(SOUND_EVENT, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
		this.corePos = corePos.immutable();
		this.looping = true;
		this.delay = 0;
		this.attenuation = Attenuation.NONE;
		this.relative = false;
		this.x = corePos.getX() + 0.5;
		this.y = corePos.getY() + 0.5;
		this.z = corePos.getZ() + 0.5;
		this.volume = 0.05f;
		this.pitch = 1.05f;
	}

	@Override
	public CompletableFuture<AudioStream> getAudioStream(
		SoundBufferLibrary loader, ResourceLocation id, boolean repeatInstantly
	) {
		return CompletableFuture.completedFuture(new ProceduralAudioStreams.AetherTurbineStream());
	}

	@Override
	public void tick() {
		Minecraft mc = Minecraft.getInstance();
		Level level = mc.level;
		if (level == null || mc.player == null) {
			this.stop();
			return;
		}
		BlockEntity be = level.getBlockEntity(this.corePos);
		if (!(be instanceof AetherReactorCoreBlockEntity core) || core.isRemoved()) {
			this.stop();
			return;
		}
		BlockState state = level.getBlockState(this.corePos);
		if (!state.is(com.galacticpurpose.registry.ModBlocks.AETHER_REACTOR_CORE)) {
			this.stop();
			return;
		}
		boolean deployed = state.getOptionalValue(AetherReactorCoreBlock.DEPLOYED).orElse(false);
		boolean active = state.getOptionalValue(AetherReactorCoreBlock.LIT).orElse(false);
		if (!deployed && !active) {
			this.stop();
			return;
		}

		double dist = Math.sqrt(mc.player.distanceToSqr(this.x, this.y, this.z));
		if (dist > MAX_AUDIBLE_RANGE + 8.0) {
			this.stop();
			return;
		}

		float norm = Mth.clamp(1.0f - (float) (dist / MAX_AUDIBLE_RANGE), 0.0f, 1.0f);
		float falloff = (float) Math.pow(norm, 1.10);
		float stateGain = active ? 0.85f : 0.35f;
		this.volume = Mth.clamp(falloff * stateGain, 0.01f, 0.88f);

		long gt = level.getGameTime();
		this.pitch = (active ? 1.18f : 0.78f) + 0.03f * Mth.sin(gt * 0.09f);
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}
}
