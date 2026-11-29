package com.galacticpurpose.climate;

import com.galacticpurpose.food.ExoNutritionTicker;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.stellar.StellarStage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * Budgeted, structure-preserving daytime solar scorching engine for Overworld CRITICAL and TERMINAL phases.
 * Withers exposed flora/crops, dries soil to coarse dirt/ember ash, scorches forest canopies, and
 * evaporates exposed shallow water sources under the swollen Red Giant sun.
 */
public final class EarthSolarScorcher {
	private static final long TICKS_PER_DAY = 24000L;
	private static final int HORIZONTAL_RADIUS = 28;
	private static final int CRITICAL_OPS_PER_TICK = 2;
	private static final int TERMINAL_OPS_PER_TICK = 5;

	private EarthSolarScorcher() {
	}

	/**
	 * Pure deterministic gate for daytime solar scorching under the dying Red Giant sun.
	 */
	public static boolean shouldScorchAt(CollapsePhase phase, StellarStage stage, long timeOfDay, float severity) {
		if (stage == null || !stage.isDyingSunPresent() || phase == null) {
			return false;
		}
		long normalizedTime = Math.floorMod(timeOfDay, TICKS_PER_DAY);
		if (normalizedTime >= 12_000L) {
			return false;
		}
		if (phase == CollapsePhase.TERMINAL) {
			return true;
		}
		return phase == CollapsePhase.CRITICAL && severity >= 0.45f;
	}

	/**
	 * Runs budgeted random environmental scorching near online players in the Overworld.
	 */
	public static void tickScorching(
		ServerLevel overworld,
		CollapsePhase phase,
		StellarStage stage,
		long timeOfDay,
		float severity
	) {
		if (!shouldScorchAt(phase, stage, timeOfDay, severity)) {
			return;
		}
		List<ServerPlayer> players = overworld.players();
		if (players.isEmpty()) {
			return;
		}
		RandomSource random = overworld.random;
		int budget = phase == CollapsePhase.TERMINAL ? TERMINAL_OPS_PER_TICK : CRITICAL_OPS_PER_TICK;
		for (int i = 0; i < budget; i++) {
			ServerPlayer anchor = players.get(random.nextInt(players.size()));
			int x = anchor.getBlockX() + random.nextInt(HORIZONTAL_RADIUS * 2 + 1) - HORIZONTAL_RADIUS;
			int z = anchor.getBlockZ() + random.nextInt(HORIZONTAL_RADIUS * 2 + 1) - HORIZONTAL_RADIUS;
			BlockPos sample = new BlockPos(x, anchor.getBlockY(), z);
			if (overworld.isLoaded(sample)) {
				tryScorchColumn(overworld, sample, phase, random);
			}
		}
	}

	/**
	 * Attempts one daytime scorch transition on the highest exposed surface or foliage block in a column.
	 */
	public static boolean tryScorchColumn(
		ServerLevel level,
		BlockPos columnSample,
		CollapsePhase phase,
		RandomSource random
	) {
		BlockPos worldTop = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, columnSample);
		BlockPos surfacePos = worldTop.below();
		if (!level.isLoaded(surfacePos) || !level.isLoaded(worldTop)) {
			return false;
		}
		if (level.getBlockEntity(surfacePos) != null || level.getBlockEntity(worldTop) != null) {
			return false;
		}

		BlockState topState = level.getBlockState(worldTop);
		BlockState surfaceState = level.getBlockState(surfacePos);

		// 1. Natural tree canopy foliage scorches and sheds embers under exposed sun
		if (surfaceState.is(BlockTags.LEAVES)
			&& !surfaceState.getOptionalValue(LeavesBlock.PERSISTENT).orElse(false)
			&& level.canSeeSky(worldTop)) {
			if (phase == CollapsePhase.TERMINAL && random.nextInt(3) == 0) {
				level.setBlock(surfacePos, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
			} else {
				level.removeBlock(surfacePos, false);
			}
			spawnHeatParticles(level, surfacePos, true);
			return true;
		}

		// 2. Exposed shallow surface water evaporates into rising steam
		if (surfaceState.is(Blocks.WATER) && surfaceState.getFluidState().isSource() && level.canSeeSky(worldTop)) {
			boolean shallow = !level.getBlockState(surfacePos.below(2)).is(Blocks.WATER);
			if (shallow || (phase == CollapsePhase.TERMINAL && random.nextInt(3) == 0)) {
				level.setBlock(surfacePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				level.sendParticles(
					ParticleTypes.CLOUD,
					surfacePos.getX() + 0.5,
					surfacePos.getY() + 0.85,
					surfacePos.getZ() + 0.5,
					4, 0.25, 0.2, 0.25, 0.03
				);
				if (random.nextInt(4) == 0) {
					level.playSound(null, surfacePos, SoundEvents.FIRE_EXTINGUISH, SoundSource.AMBIENT, 0.22f, 1.35f);
				}
				return true;
			}
			return false;
		}

		// 3. Exposed ground flora, unprotected crops/saplings, and moist topsoil wilt and bake dry
		BlockPos groundEmpty = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, columnSample);
		BlockPos groundPos = groundEmpty.below();
		if (!level.isLoaded(groundPos) || !level.isLoaded(groundEmpty)
			|| level.getBlockEntity(groundPos) != null || level.getBlockEntity(groundEmpty) != null) {
			return false;
		}
		if (ExoNutritionTicker.hasGreenhouseRoof(level, groundEmpty)) {
			return false;
		}
		BlockState groundState = level.getBlockState(groundPos);
		BlockState aboveGroundState = level.getBlockState(groundEmpty);

		if (isScorchablePlant(aboveGroundState) && level.canSeeSky(groundEmpty)) {
			level.destroyBlock(groundEmpty, false);
			spawnHeatParticles(level, groundEmpty, phase == CollapsePhase.TERMINAL);
			if (phase == CollapsePhase.TERMINAL && random.nextInt(4) == 0 && Blocks.FIRE.defaultBlockState().canSurvive(level, groundEmpty)) {
				level.setBlock(groundEmpty, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
			}
			return true;
		}

		if ((groundState.is(Blocks.GRASS_BLOCK) || groundState.is(Blocks.PODZOL) || groundState.is(Blocks.FARMLAND))
			&& level.canSeeSky(groundEmpty)) {
			BlockState baked = (phase == CollapsePhase.TERMINAL && random.nextInt(4) == 0)
				? ModBlocks.EMBER_ASH.defaultBlockState()
				: Blocks.COARSE_DIRT.defaultBlockState();
			level.setBlock(groundPos, baked, Block.UPDATE_ALL);
			if (aboveGroundState.isAir() && phase == CollapsePhase.TERMINAL && random.nextInt(8) == 0) {
				level.setBlock(groundEmpty, Blocks.FIRE.defaultBlockState(), Block.UPDATE_ALL);
			}
			spawnHeatParticles(level, groundPos, phase == CollapsePhase.TERMINAL);
			return true;
		}

		return false;
	}

	private static boolean isScorchablePlant(BlockState state) {
		Block b = state.getBlock();
		return b instanceof CropBlock
			|| b instanceof SaplingBlock
			|| state.is(Blocks.SHORT_GRASS)
			|| state.is(Blocks.TALL_GRASS)
			|| state.is(Blocks.FERN)
			|| state.is(Blocks.LARGE_FERN)
			|| state.is(BlockTags.FLOWERS);
	}

	private static void spawnHeatParticles(ServerLevel level, BlockPos pos, boolean emberBurst) {
		level.sendParticles(
			ParticleTypes.SMOKE,
			pos.getX() + 0.5,
			pos.getY() + 0.9,
			pos.getZ() + 0.5,
			3, 0.25, 0.2, 0.25, 0.02
		);
		if (emberBurst) {
			level.sendParticles(
				ParticleTypes.FLAME,
				pos.getX() + 0.5,
				pos.getY() + 0.85,
				pos.getZ() + 0.5,
				2, 0.2, 0.15, 0.2, 0.015
			);
		}
	}
}
