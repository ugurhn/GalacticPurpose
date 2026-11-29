package com.galacticpurpose.block;

import com.galacticpurpose.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Biosphere Restoration Emitter operating on Overworld under a newborn star to heal scarred terrain
 * and stabilize Earth at 100% self-sustaining equilibrium (0 RF/t afterward).
 */
public class ArkBiosphereCoreBlock extends BaseEntityBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final MapCodec<ArkBiosphereCoreBlock> CODEC = simpleCodec(ArkBiosphereCoreBlock::new);
	private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0);

	public ArkBiosphereCoreBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(LIT, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ArkBiosphereCoreBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
		Level level, BlockState state, BlockEntityType<T> type
	) {
		return level.isClientSide
			? null
			: createTickerHelper(type, ModBlockEntities.ARK_BIOSPHERE_CORE, ArkBiosphereCoreBlockEntity::serverTick);
	}

	@Override
	protected ItemInteractionResult useItemOn(
		ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
	) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof ArkBiosphereCoreBlockEntity be) {
			if (be.tryConsumeCatalystOrCharge(stack, player, hand)) {
				return ItemInteractionResult.SUCCESS;
			}
			be.reportStatus(player);
			return ItemInteractionResult.SUCCESS;
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected InteractionResult useWithoutItem(
		BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit
	) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof ArkBiosphereCoreBlockEntity be) {
			be.reportStatus(player);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
