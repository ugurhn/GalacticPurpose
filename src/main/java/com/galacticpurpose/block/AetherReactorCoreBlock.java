package com.galacticpurpose.block;

import com.galacticpurpose.item.StructureAssemblerItem;
import com.galacticpurpose.reactor.AetherReactorValidator;
import com.galacticpurpose.registry.ModBlockEntities;
import com.galacticpurpose.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

/**
 * Center controller of the 7x7x7 Ultimate MHD Sanctuary Aether Reactor generating 25,000-35,000 RF/t.
 */
public class AetherReactorCoreBlock extends BaseEntityBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final BooleanProperty DEPLOYED = BooleanProperty.create("deployed");
	public static final MapCodec<AetherReactorCoreBlock> CODEC = simpleCodec(AetherReactorCoreBlock::new);

	public AetherReactorCoreBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(LIT, false).setValue(DEPLOYED, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT, DEPLOYED);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.getValue(DEPLOYED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new AetherReactorCoreBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
		Level level, BlockState state, BlockEntityType<T> type
	) {
		if (level.isClientSide) {
			return null;
		}
		return createTickerHelper(type, ModBlockEntities.AETHER_REACTOR_CORE, AetherReactorCoreBlockEntity::serverTick);
	}

	@Override
	protected ItemInteractionResult useItemOn(
		ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
	) {
		if (stack.is(ModItems.STRUCTURE_ASSEMBLER)) {
			if (!level.isClientSide) {
				StructureAssemblerItem.assembleAetherReactor(level, pos, player);
			}
			return ItemInteractionResult.sidedSuccess(level.isClientSide);
		}
		return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
	}

	@Override
	protected InteractionResult useWithoutItem(
		BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit
	) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof AetherReactorCoreBlockEntity core) {
			if (player.isShiftKeyDown()) {
				AetherReactorValidator.ValidationResult res = AetherReactorValidator.validate(level, pos);
				if (res.valid()) {
					player.displayClientMessage(
						Component.translatable(
							"message.galacticpurpose.reactor_valid",
							core.lastOutputPerTick(),
							core.energyStorage().getAmount(),
							core.energyStorage().getCapacity()
						).withStyle(ChatFormatting.AQUA),
						true
					);
				} else {
					player.displayClientMessage(
						Component.translatable(
							"message.galacticpurpose.reactor_incomplete",
							Component.translatable(res.missingBlockKey()),
							res.relX(), res.relY(), res.relZ()
						).withStyle(ChatFormatting.RED),
						false
					);
				}
			} else {
				player.openMenu(core);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LIT)) {
			return;
		}
		for (int i = 0; i < 2; i++) {
			double ang = random.nextDouble() * Math.PI * 2.0;
			double r = 1.2 + random.nextDouble() * 1.4;
			level.addParticle(
				com.galacticpurpose.registry.ModParticles.AETHER_MOTE,
				pos.getX() + 0.5 + Math.cos(ang) * r,
				pos.getY() + 0.5 + (random.nextDouble() - 0.5) * 2.2,
				pos.getZ() + 0.5 + Math.sin(ang) * r,
				-Math.sin(ang) * 0.04, 0.03, Math.cos(ang) * 0.04
			);
		}
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof AetherReactorCoreBlockEntity core) {
			Containers.dropContents(level, pos, core);
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}
}
