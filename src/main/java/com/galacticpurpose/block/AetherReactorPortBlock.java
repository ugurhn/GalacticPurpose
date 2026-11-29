package com.galacticpurpose.block;

import com.galacticpurpose.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Energy extraction & operator access port embedded in the 7x7x7 Aether Reactor frame; pushes up to 60,000 RF/t.
 */
public class AetherReactorPortBlock extends BaseEntityBlock {
	public static final MapCodec<AetherReactorPortBlock> CODEC = simpleCodec(AetherReactorPortBlock::new);

	public AetherReactorPortBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new AetherReactorPortBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
		Level level, BlockState state, BlockEntityType<T> type
	) {
		if (level.isClientSide) {
			return null;
		}
		return createTickerHelper(type, ModBlockEntities.AETHER_REACTOR_PORT, AetherReactorPortBlockEntity::serverTick);
	}

	@Override
	protected InteractionResult useWithoutItem(
		BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit
	) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof AetherReactorPortBlockEntity port) {
			AetherReactorCoreBlockEntity core = port.findLinkedCore();
			if (core == null) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.reactor_port_unlinked").withStyle(ChatFormatting.YELLOW),
					true
				);
			} else if (player.isShiftKeyDown()) {
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.reactor_valid",
						core.lastOutputPerTick(),
						core.energyStorage().getAmount(),
						core.energyStorage().getCapacity()
					).withStyle(core.isMultiblockValid() ? ChatFormatting.AQUA : ChatFormatting.RED),
					true
				);
			} else {
				player.openMenu(core);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}
