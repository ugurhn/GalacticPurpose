package com.galacticpurpose.block;

import com.galacticpurpose.compat.SpaceCompatManager;
import com.galacticpurpose.registry.ModBlockEntities;
import com.galacticpurpose.ship.StarshipFlightPhysics;
import com.galacticpurpose.terraforming.MarsMagnetosphereRules;
import com.galacticpurpose.terraforming.MarsTerraformingState;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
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
 * Planetary Magnetosphere Field Generator Tower deployed across Mars's 6 dipole sectors via Horizon Lander.
 */
public class MagnetosphereTowerBlock extends BaseEntityBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final MapCodec<MagnetosphereTowerBlock> CODEC = simpleCodec(MagnetosphereTowerBlock::new);
	private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0);

	public MagnetosphereTowerBlock(Properties properties) {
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
		return new MagnetosphereTowerBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide) {
			return null;
		}
		return createTickerHelper(type, ModBlockEntities.MAGNETOSPHERE_TOWER, MagnetosphereTowerBlockEntity::serverTick);
	}

	@Override
	protected ItemInteractionResult useItemOn(
		ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
	) {
		if (stack.is(com.galacticpurpose.registry.ModItems.STRUCTURE_ASSEMBLER)) {
			if (!level.isClientSide) {
				com.galacticpurpose.item.StructureAssemblerItem.assemblePowerMultiblock(
					level,
					pos,
					player,
					com.galacticpurpose.power.PowerMultiblockValidator.MAGNETOSPHERE_SPIRE_LAYOUT,
					"block.galacticpurpose.magnetosphere_tower"
				);
			}
			return ItemInteractionResult.sidedSuccess(level.isClientSide);
		}
		if (!stack.isEmpty() && level.getBlockEntity(pos) instanceof MagnetosphereTowerBlockEntity tower) {
			EnergyStorage itemEnergy = EnergyStorage.ITEM.find(stack, ContainerItemContext.forPlayerInteraction(player, hand));
			if (itemEnergy != null && itemEnergy.supportsExtraction()) {
				if (!level.isClientSide) {
					long rate = player.isShiftKeyDown() ? itemEnergy.getAmount() : 250_000L;
					long moved = EnergyStorageUtil.move(itemEnergy, tower.energyStorage(), Math.max(1L, rate), null);
					player.displayClientMessage(
						Component.translatable(
							"message.galacticpurpose.magneto_charged",
							moved,
							tower.energyStorage().getAmount() / 1000L,
							tower.energyStorage().getCapacity() / 1000L
						).withStyle(ChatFormatting.AQUA),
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
		if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof MagnetosphereTowerBlockEntity tower) {
			if (!SpaceCompatManager.get().isMars(sl)) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.magneto_mars_only").withStyle(ChatFormatting.RED),
					false
				);
				return InteractionResult.CONSUME;
			}
			var spireCheck = com.galacticpurpose.power.PowerMultiblockValidator.validateMagnetosphereSpire(sl, pos);
			int sector = MarsMagnetosphereRules.sectorIndexForPos(pos.getX(), pos.getZ());
			MarsTerraformingState mars = MarsTerraformingState.get(sl);
			if (sector >= 0 && !spireCheck.valid()) {
				BlockPos off = spireCheck.missingOffset();
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.magneto_spire_incomplete",
						sector + 1,
						Component.translatable(spireCheck.expectedBlockKey()),
						off.getX(), off.getY(), off.getZ()
					).withStyle(ChatFormatting.GOLD),
					false
				);
			} else if (sector < 0) {
				player.displayClientMessage(
					Component.translatable(
						tower.isActive()
							? "message.galacticpurpose.magneto_local_dome_active"
							: "message.galacticpurpose.magneto_local_dome_low_power",
						tower.energyStorage().getAmount() / 1000L,
						tower.energyStorage().getCapacity() / 1000L
					).withStyle(tower.isActive() ? ChatFormatting.AQUA : ChatFormatting.YELLOW),
					false
				);
				int nearest = MarsMagnetosphereRules.nearestMissingSector(mars.magnetosphereMask(), pos.getX(), pos.getZ());
				if (nearest >= 0) {
					int tx = MarsMagnetosphereRules.SECTOR_COORDS[nearest][0];
					int tz = MarsMagnetosphereRules.SECTOR_COORDS[nearest][1];
					int dist = (int) Math.round(Math.hypot(tx - pos.getX(), tz - pos.getZ()));
					String dir = StarshipFlightPhysics.computeCompassBearing(tx - pos.getX(), tz - pos.getZ());
					player.displayClientMessage(
						Component.translatable("message.galacticpurpose.magneto_wrong_sector", nearest + 1, tx, tz, dist, dir)
							.withStyle(ChatFormatting.GRAY),
						false
					);
				}
			} else {
				int count = MarsMagnetosphereRules.activeTowerCount(mars.magnetosphereMask());
				player.displayClientMessage(
					Component.translatable(
						tower.isActive()
							? "message.galacticpurpose.magneto_status_active"
							: "message.galacticpurpose.magneto_status_low_power",
						sector + 1,
						count,
						tower.energyStorage().getAmount() / 1000L,
						tower.energyStorage().getCapacity() / 1000L
					).withStyle(tower.isActive() ? ChatFormatting.AQUA : ChatFormatting.YELLOW),
					false
				);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!state.is(newState.getBlock()) && level instanceof ServerLevel sl && SpaceCompatManager.get().isMars(sl)) {
			MarsTerraformingState.get(sl).removeLocalMagnetosphereDome(pos);
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LIT)) {
			return;
		}
		for (int i = 0; i < 3; i++) {
			level.addParticle(
				com.galacticpurpose.registry.ModParticles.AETHER_MOTE,
				pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.6,
				pos.getY() + 1.2 + random.nextDouble() * 4.0,
				pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.6,
				0.0, 0.25, 0.0
			);
		}
		if (random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0.0, 0.15, 0.0);
		}
	}
}
