package com.galacticpurpose.block;

import com.galacticpurpose.registry.ModBlockEntities;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import team.reborn.energy.api.EnergyStorage;

import java.util.EnumMap;
import java.util.Map;

/**
 * Native TeamReborn Energy conduit block connecting generators, batteries, machines,
 * Wormhole Cores, Aether Reactors, and Magnetosphere Towers with zero external mod dependencies.
 */
public class FluxCableBlock extends BaseEntityBlock {
	public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
	public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
	public static final BooleanProperty EAST = BlockStateProperties.EAST;
	public static final BooleanProperty WEST = BlockStateProperties.WEST;
	public static final BooleanProperty UP = BlockStateProperties.UP;
	public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

	private static final Map<Direction, BooleanProperty> DIR_PROPS = new EnumMap<>(Direction.class);
	private static final VoxelShape CORE_SHAPE = Block.box(5.0, 5.0, 5.0, 11.0, 11.0, 11.0);
	private static final Map<Direction, VoxelShape> ARM_SHAPES = new EnumMap<>(Direction.class);

	static {
		DIR_PROPS.put(Direction.NORTH, NORTH);
		DIR_PROPS.put(Direction.SOUTH, SOUTH);
		DIR_PROPS.put(Direction.EAST, EAST);
		DIR_PROPS.put(Direction.WEST, WEST);
		DIR_PROPS.put(Direction.UP, UP);
		DIR_PROPS.put(Direction.DOWN, DOWN);

		ARM_SHAPES.put(Direction.NORTH, Block.box(5.5, 5.5, 0.0, 10.5, 10.5, 5.0));
		ARM_SHAPES.put(Direction.SOUTH, Block.box(5.5, 5.5, 11.0, 10.5, 10.5, 16.0));
		ARM_SHAPES.put(Direction.WEST, Block.box(0.0, 5.5, 5.5, 5.0, 10.5, 10.5));
		ARM_SHAPES.put(Direction.EAST, Block.box(11.0, 5.5, 5.5, 16.0, 10.5, 10.5));
		ARM_SHAPES.put(Direction.DOWN, Block.box(5.5, 0.0, 5.5, 10.5, 5.0, 10.5));
		ARM_SHAPES.put(Direction.UP, Block.box(5.5, 11.0, 5.5, 10.5, 16.0, 10.5));
	}

	public static final MapCodec<FluxCableBlock> CODEC = RecordCodecBuilder.mapCodec(instance ->
		instance.group(
			propertiesCodec(),
			Codec.BOOL.fieldOf("superconductor").forGetter(FluxCableBlock::isSuperconductor)
		).apply(instance, FluxCableBlock::new)
	);

	private final boolean superconductor;

	public FluxCableBlock(Properties properties, boolean superconductor) {
		super(properties);
		this.superconductor = superconductor;
		this.registerDefaultState(this.stateDefinition.any()
			.setValue(NORTH, false)
			.setValue(SOUTH, false)
			.setValue(EAST, false)
			.setValue(WEST, false)
			.setValue(UP, false)
			.setValue(DOWN, false));
	}

	public boolean isSuperconductor() {
		return this.superconductor;
	}

	public long maxTransferPerTick() {
		return this.superconductor ? 50_000L : 4_000L;
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(NORTH, SOUTH, EAST, WEST, UP, DOWN);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return updateConnections(context.getLevel(), context.getClickedPos(), this.defaultBlockState());
	}

	@Override
	protected BlockState updateShape(
		BlockState state, Direction dir, BlockState neighborState,
		LevelAccessor level, BlockPos pos, BlockPos neighborPos
	) {
		if (level instanceof Level realLevel) {
			return state.setValue(DIR_PROPS.get(dir), canConnect(realLevel, neighborPos, dir.getOpposite(), neighborState));
		}
		return state.setValue(DIR_PROPS.get(dir), neighborState.getBlock() instanceof FluxCableBlock);
	}

	private BlockState updateConnections(Level level, BlockPos pos, BlockState base) {
		BlockState state = base;
		for (Direction dir : Direction.values()) {
			BlockPos nPos = pos.relative(dir);
			state = state.setValue(DIR_PROPS.get(dir), canConnect(level, nPos, dir.getOpposite(), level.getBlockState(nPos)));
		}
		return state;
	}

	private static boolean canConnect(Level level, BlockPos neighborPos, Direction fromSide, BlockState neighborState) {
		if (neighborState.getBlock() instanceof FluxCableBlock) {
			return true;
		}
		return EnergyStorage.SIDED.find(level, neighborPos, fromSide) != null;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		VoxelShape shape = CORE_SHAPE;
		for (Direction dir : Direction.values()) {
			if (state.getValue(DIR_PROPS.get(dir))) {
				shape = Shapes.or(shape, ARM_SHAPES.get(dir));
			}
		}
		return shape;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new FluxCableBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide) {
			return null;
		}
		return createTickerHelper(type, ModBlockEntities.FLUX_CABLE, FluxCableBlockEntity::serverTick);
	}
}
