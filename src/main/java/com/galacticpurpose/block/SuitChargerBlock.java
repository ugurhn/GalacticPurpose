package com.galacticpurpose.block;

import com.galacticpurpose.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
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
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;

/**
 * Inductive charging pad that rapidly recharges equipped situational Chestplate armor and carried Energy Cells
 * when a player stands on top of it, or when right-clicked directly with a suit piece/battery.
 */
public class SuitChargerBlock extends BaseEntityBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final MapCodec<SuitChargerBlock> CODEC = simpleCodec(SuitChargerBlock::new);
	private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 6.0, 16.0);

	public SuitChargerBlock(Properties properties) {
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
		return new SuitChargerBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
		Level level, BlockState state, BlockEntityType<T> type
	) {
		if (level.isClientSide) {
			return null;
		}
		return createTickerHelper(type, ModBlockEntities.SUIT_CHARGER, SuitChargerBlockEntity::serverTick);
	}

	@Override
	protected ItemInteractionResult useItemOn(
		ItemStack stack, BlockState state, Level level, BlockPos pos,
		Player player, InteractionHand hand, BlockHitResult hit
	) {
		EnergyStorage itemEnergy = EnergyStorage.ITEM.find(stack, ContainerItemContext.forPlayerInteraction(player, hand));
		if (itemEnergy == null) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof SuitChargerBlockEntity charger) {
			if (itemEnergy.supportsInsertion() && itemEnergy.getAmount() < itemEnergy.getCapacity()
				&& charger.energyStorage().getAmount() > 0L) {
				long moved = EnergyStorageUtil.move(charger.energyStorage(), itemEnergy, 50_000L, null);
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.suit_charger_charged_item",
						moved,
						itemEnergy.getAmount(),
						itemEnergy.getCapacity()
					).withStyle(ChatFormatting.AQUA),
					true
				);
			} else if (itemEnergy.supportsExtraction() && charger.energyStorage().getAmount() < charger.energyStorage().getCapacity()) {
				long moved = EnergyStorageUtil.move(itemEnergy, charger.energyStorage(), 50_000L, null);
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.suit_charger_status",
						charger.energyStorage().getAmount(),
						charger.energyStorage().getCapacity()
					).withStyle(moved > 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW),
					true
				);
			} else {
				sendStatus(player, charger);
			}
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected InteractionResult useWithoutItem(
		BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit
	) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof SuitChargerBlockEntity charger) {
			sendStatus(player, charger);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	private static void sendStatus(Player player, SuitChargerBlockEntity charger) {
		player.displayClientMessage(
			Component.translatable(
				"message.galacticpurpose.suit_charger_status",
				charger.energyStorage().getAmount(),
				charger.energyStorage().getCapacity()
			).withStyle(charger.energyStorage().getAmount() > 0 ? ChatFormatting.AQUA : ChatFormatting.YELLOW),
			true
		);
	}
}
