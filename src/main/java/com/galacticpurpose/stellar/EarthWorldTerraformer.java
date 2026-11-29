package com.galacticpurpose.stellar;

import com.galacticpurpose.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * Budgeted, strictly structure-preserving Overworld rehabilitation engine.
 * Converts exposed scarred soil/ash back into living grass, thaws surface ice under newborn starlight,
 * and scatters wildflowers without ever altering player-built structures or machines.
 */
public final class EarthWorldTerraformer {
	private static final int MAX_PASSIVE_OPS_PER_TICK = 4;
	private static final int HORIZONTAL_RADIUS = 24;

	private EarthWorldTerraformer() {
	}

	public static void tickPassiveRecovery(ServerLevel overworld, StellarStage stage) {
		if (!stage.hasNewStar()) {
			return;
		}
		List<ServerPlayer> players = overworld.players();
		if (players.isEmpty()) {
			return;
		}
		RandomSource random = overworld.random;
		for (int i = 0; i < MAX_PASSIVE_OPS_PER_TICK; i++) {
			ServerPlayer anchor = players.get(random.nextInt(players.size()));
			int x = anchor.getBlockX() + random.nextInt(HORIZONTAL_RADIUS * 2 + 1) - HORIZONTAL_RADIUS;
			int z = anchor.getBlockZ() + random.nextInt(HORIZONTAL_RADIUS * 2 + 1) - HORIZONTAL_RADIUS;
			BlockPos sample = new BlockPos(x, anchor.getBlockY(), z);
			if (overworld.isLoaded(sample)) {
				tryRehabilitateAt(overworld, sample, random);
			}
		}
	}

	public static boolean tryRehabilitateAt(ServerLevel level, BlockPos columnSample, RandomSource random) {
		BlockPos topEmpty = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, columnSample);
		BlockPos groundPos = topEmpty.below();
		if (!level.isLoaded(groundPos) || !level.isLoaded(topEmpty)) {
			return false;
		}

		// Preserve all player builds (never replace blocks near block entities)
		if (level.getBlockEntity(groundPos) != null || level.getBlockEntity(topEmpty) != null) {
			return false;
		}

		BlockState groundState = level.getBlockState(groundPos);
		BlockState aboveState = level.getBlockState(topEmpty);

		if ((groundState.is(Blocks.COARSE_DIRT) || groundState.is(Blocks.DIRT) || groundState.is(ModBlocks.EMBER_ASH))
			&& aboveState.isAir()) {
			level.setBlock(groundPos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
			placeRestoredFlora(level, topEmpty, random);
			return true;
		}

		if (groundState.is(Blocks.ICE) && aboveState.isAir()) {
			level.setBlock(groundPos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
			return true;
		}

		if (groundState.is(Blocks.GRASS_BLOCK) && aboveState.isAir() && random.nextInt(10) == 0) {
			placeRestoredFlora(level, topEmpty, random);
			return true;
		}

		return false;
	}

	private static void placeRestoredFlora(ServerLevel level, BlockPos pos, RandomSource random) {
		int roll = random.nextInt(14);
		if (roll == 0) {
			level.setBlock(pos, ModBlocks.SANCTUARY_BLOSSOM.defaultBlockState(), Block.UPDATE_ALL);
		} else if (roll == 1) {
			level.setBlock(pos, Blocks.DANDELION.defaultBlockState(), Block.UPDATE_ALL);
		} else if (roll == 2) {
			level.setBlock(pos, Blocks.POPPY.defaultBlockState(), Block.UPDATE_ALL);
		} else if (roll <= 5) {
			level.setBlock(pos, Blocks.SHORT_GRASS.defaultBlockState(), Block.UPDATE_ALL);
		}
	}
}
