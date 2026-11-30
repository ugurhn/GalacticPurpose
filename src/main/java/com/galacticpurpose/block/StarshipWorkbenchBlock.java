package com.galacticpurpose.block;

import com.galacticpurpose.item.StructureAssemblerItem;
import com.galacticpurpose.power.PowerMultiblockValidator;
import com.galacticpurpose.registry.ModBlockEntities;
import com.galacticpurpose.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Control Console for the 9x6x9 Multiblock Starship Shipyard (Drydock Gantry).
 * Right-click with the Structure Assembler wand to auto-build the 9x6x9 gantry from inventory;
 * open the console to load 8 starship modules + 100k RF and physically fabricate a Horizon Lander on the bay pad!
 */
public class StarshipWorkbenchBlock extends BaseEntityBlock {
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	public static final MapCodec<StarshipWorkbenchBlock> CODEC = simpleCodec(StarshipWorkbenchBlock::new);
	private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 15.0, 16.0);

	public StarshipWorkbenchBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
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
		return new StarshipWorkbenchBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide
			? createTickerHelper(type, ModBlockEntities.STARSHIP_WORKBENCH, StarshipWorkbenchBlockEntity::clientTick)
			: createTickerHelper(type, ModBlockEntities.STARSHIP_WORKBENCH, StarshipWorkbenchBlockEntity::serverTick);
	}

	@Override
	protected ItemInteractionResult useItemOn(
		ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
	) {
		if (stack.is(ModItems.STRUCTURE_ASSEMBLER)) {
			if (!level.isClientSide) {
				StructureAssemblerItem.assembleShipyard(
					level,
					pos,
					state.getValue(FACING),
					player
				);
				if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof StarshipWorkbenchBlockEntity be) {
					be.checkAndRefreshStatus(sl);
				}
			}
			return ItemInteractionResult.sidedSuccess(level.isClientSide);
		}
		return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
	}

	@Override
	protected InteractionResult useWithoutItem(
		BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit
	) {
		if (!level.isClientSide && level instanceof ServerLevel sl && player instanceof ServerPlayer sp
			&& level.getBlockEntity(pos) instanceof StarshipWorkbenchBlockEntity be) {
			boolean valid = be.checkAndRefreshStatus(sl);
			if (player.isShiftKeyDown() && !valid) {
				PowerMultiblockValidator.ValidationResult check =
					PowerMultiblockValidator.validateShipyard(level, pos, state.getValue(FACING));
				BlockPos off = check.missingOffset();
				BlockPos absPos = pos.offset(off);
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.multiblock_incomplete",
						Component.translatable(check.expectedBlockKey()),
						absPos.getX(), absPos.getY(), absPos.getZ()
					).withStyle(ChatFormatting.YELLOW),
					false
				);
				return InteractionResult.SUCCESS;
			}
			sp.openMenu(be);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof StarshipWorkbenchBlockEntity be) {
			Containers.dropContents(level, pos, be);
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}
}
