package com.galacticpurpose.block;

import com.galacticpurpose.item.StructureAssemblerItem;
import com.galacticpurpose.power.PowerMultiblockValidator;
import com.galacticpurpose.registry.ModBlockEntities;
import com.galacticpurpose.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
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
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;

/**
 * 3x3x3 Multiblock Planetary Fuel Turbine Generator (Assembler-buildable!).
 */
public class FuelTurbineCoreBlock extends BaseEntityBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final MapCodec<FuelTurbineCoreBlock> CODEC = simpleCodec(FuelTurbineCoreBlock::new);

	public FuelTurbineCoreBlock(Properties properties) {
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
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new FuelTurbineCoreBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.FUEL_TURBINE_CORE, FuelTurbineCoreBlockEntity::serverTick);
	}

	@Override
	protected ItemInteractionResult useItemOn(
		ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
	) {
		if (stack.is(ModItems.STRUCTURE_ASSEMBLER)) {
			if (!level.isClientSide) {
				StructureAssemblerItem.assemblePowerMultiblock(level, pos, player, PowerMultiblockValidator.FUEL_TURBINE_LAYOUT, "block.galacticpurpose.fuel_turbine_core");
			}
			return ItemInteractionResult.sidedSuccess(level.isClientSide);
		}
		if (level.getBlockEntity(pos) instanceof FuelTurbineCoreBlockEntity turbine) {
			if (FuelTurbineCoreBlockEntity.fuelSpecFor(stack) != null) {
				if (!level.isClientSide) {
					if (turbine.tryInsertFuel(stack, player.isShiftKeyDown())) {
						level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.8f, 1.15f);
						player.displayClientMessage(
							Component.translatable(
								"message.galacticpurpose.fuel_turbine_fueled",
								turbine.activeRfPerTick(),
								turbine.remainingBurnSeconds()
							).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
							true
						);
					}
				}
				return ItemInteractionResult.sidedSuccess(level.isClientSide);
			}
			EnergyStorage itemEnergy = EnergyStorage.ITEM.find(stack, ContainerItemContext.forPlayerInteraction(player, hand));
			if (itemEnergy != null && itemEnergy.supportsInsertion()) {
				if (!level.isClientSide) {
					long rate = player.isShiftKeyDown() ? turbine.energyStorage().getAmount() : 100_000L;
					long moved = EnergyStorageUtil.move(turbine.energyStorage(), itemEnergy, Math.max(1L, rate), null);
					player.displayClientMessage(
						Component.translatable("message.galacticpurpose.solar_generator_charged_item", moved, itemEnergy.getAmount(), itemEnergy.getCapacity())
							.withStyle(ChatFormatting.AQUA),
						true
					);
				}
				return ItemInteractionResult.sidedSuccess(level.isClientSide);
			}
		}
		return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof FuelTurbineCoreBlockEntity turbine) {
			PowerMultiblockValidator.ValidationResult check = PowerMultiblockValidator.validateFuelTurbine(level, pos);
			if (!check.valid()) {
				BlockPos off = check.missingOffset();
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.multiblock_incomplete",
						Component.translatable(check.expectedBlockKey()),
						off.getX(), off.getY(), off.getZ()
					).withStyle(ChatFormatting.YELLOW),
					false
				);
			} else {
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.fuel_turbine_status",
						turbine.activeRfPerTick(),
						turbine.remainingBurnSeconds(),
						turbine.energyStorage().getAmount() / 1000L,
						turbine.energyStorage().getCapacity() / 1000L
					).withStyle(turbine.activeRfPerTick() > 0 ? ChatFormatting.GOLD : ChatFormatting.AQUA),
					true
				);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LIT)) {
			return;
		}
		level.addParticle(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 2.1, pos.getZ() + 0.5, 0.0, 0.14, 0.0);
		if (random.nextBoolean()) {
			level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 2.2, pos.getZ() + 0.5, 0.0, 0.12, 0.0);
		}
	}
}
