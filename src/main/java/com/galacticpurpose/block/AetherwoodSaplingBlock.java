package com.galacticpurpose.block;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

import java.util.Optional;

/**
 * Sanctuary-native Aetherwood sapling that roots naturally on both Sanctuary Loam and Earth soils.
 */
public class AetherwoodSaplingBlock extends SaplingBlock {
	public static final ResourceKey<ConfiguredFeature<?, ?>> AETHERWOOD_TREE_KEY = ResourceKey.create(
		Registries.CONFIGURED_FEATURE,
		GalacticPurpose.id("aetherwood_tree")
	);

	public static final TreeGrower GROWER = new TreeGrower(
		"galacticpurpose_aetherwood",
		Optional.empty(),
		Optional.of(AETHERWOOD_TREE_KEY),
		Optional.empty()
	);

	public AetherwoodSaplingBlock(Properties properties) {
		super(GROWER, properties);
	}

	@Override
	protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
		return state.is(ModBlocks.SANCTUARY_LOAM) || super.mayPlaceOn(state, level, pos);
	}
}
