package com.galacticpurpose.block;

import com.galacticpurpose.compat.SpaceCompatManager;
import com.galacticpurpose.terraforming.MarsTerraformingState;
import com.galacticpurpose.terraforming.RadiationShelterChecker;
import com.galacticpurpose.terraforming.SolarStormCalculator;
import com.galacticpurpose.terraforming.SolarStormPhase;
import com.galacticpurpose.terraforming.StormSnapshot;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Early-warning radar console reporting Red Giant solar storm countdowns and bunker radiation shielding.
 */
public class SolarTelemetryMonitorBlock extends Block {
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	public static final MapCodec<SolarTelemetryMonitorBlock> CODEC = simpleCodec(SolarTelemetryMonitorBlock::new);
	private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 15.0, 15.0);

	public SolarTelemetryMonitorBlock(Properties properties) {
		super(properties);
		this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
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
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(
		BlockState state,
		Level level,
		BlockPos pos,
		Player player,
		BlockHitResult hit
	) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.SUCCESS;
		}

		RadiationShelterChecker.ShelterAssessment assessment = RadiationShelterChecker.evaluateShelter(
			serverLevel,
			BlockPos.containing(player.getX(), player.getEyeY(), player.getZ())
		);
		Component shelterText = switch (assessment.status()) {
			case SEALED -> Component.translatable("message.galacticpurpose.telemetry_shielded")
				.withStyle(ChatFormatting.GREEN);
			case LEAKY -> {
				int leakRounded = Math.max(1, Math.round((float) assessment.leakagePercent()));
				BlockPos breach = assessment.sampleBreachPos();
				yield breach != null
					? Component.translatable(
						"message.galacticpurpose.telemetry_leaky_pos",
						leakRounded,
						breach.getX(),
						breach.getY(),
						breach.getZ()
					).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
					: Component.translatable("message.galacticpurpose.telemetry_leaky", leakRounded)
						.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
			}
			case EXPOSED -> Component.translatable("message.galacticpurpose.telemetry_unshielded")
				.withStyle(ChatFormatting.RED);
		};

		if (!SpaceCompatManager.get().isMars(serverLevel)) {
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.telemetry_off_mars", shelterText),
				false
			);
			return InteractionResult.CONSUME;
		}

		MarsTerraformingState mars = MarsTerraformingState.get(serverLevel);
		StormSnapshot storm = SolarStormCalculator.evaluate(
			mars.isRedGiantActive(),
			mars.getStormCycleTicks(),
			true,
			false,
			false
		);

		Component stormStatus = switch (storm.phase()) {
			case DORMANT -> Component.translatable("message.galacticpurpose.telemetry_dormant")
				.withStyle(ChatFormatting.AQUA);
			case COUNTDOWN, WARNING -> Component.translatable(
				"message.galacticpurpose.telemetry_countdown",
				formatSeconds(storm.secondsUntilImpact())
			).withStyle(storm.phase() == SolarStormPhase.WARNING ? ChatFormatting.GOLD : ChatFormatting.YELLOW);
			case ACTIVE -> Component.translatable(
				"message.galacticpurpose.telemetry_active",
				formatSeconds(storm.secondsRemaining())
			).withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
		};

		player.displayClientMessage(
			Component.translatable("message.galacticpurpose.telemetry_report", stormStatus, shelterText),
			false
		);
		return InteractionResult.CONSUME;
	}

	private static String formatSeconds(int totalSeconds) {
		int mins = totalSeconds / 60;
		int secs = totalSeconds % 60;
		return String.format("%02d:%02d", mins, secs);
	}
}
