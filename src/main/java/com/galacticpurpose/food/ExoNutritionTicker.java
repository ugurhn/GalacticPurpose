package com.galacticpurpose.food;

import com.galacticpurpose.climate.CollapsePhase;
import com.galacticpurpose.climate.OverworldHazardTicker;
import com.galacticpurpose.climate.SolarInstabilityCalculator;
import com.galacticpurpose.compat.SpaceCompatManager;
import com.galacticpurpose.config.ModConfig;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.stellar.StellarEngineeringState;
import com.galacticpurpose.stellar.StellarStage;
import com.galacticpurpose.terraforming.MarsTerraformingState;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Coordinates greenhouse agriculture enforcement under collapsing solar skies
 * and informs players when open-sky planting fails without a greenhouse roof.
 */
public final class ExoNutritionTicker {
	private static final long TICKS_PER_DAY = 24000L;
	private static final Map<UUID, Long> LAST_HINT_TICK = new ConcurrentHashMap<>();

	private ExoNutritionTicker() {
	}

	public static void register() {
		UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			if (world.isClientSide || !(world instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
				return InteractionResult.PASS;
			}
			ItemStack held = player.getItemInHand(hand);
			if (!isCropSeedOrSapling(held)) {
				return InteractionResult.PASS;
			}
			BlockPos clickedPos = hitResult.getBlockPos();
			Block clickedBlock = world.getBlockState(clickedPos).getBlock();
			BlockPos targetPos = (clickedBlock instanceof CropBlock || clickedBlock instanceof SaplingBlock)
				? clickedPos
				: clickedPos.relative(hitResult.getDirection());
			if (shouldBlockCropGrowth(serverLevel, targetPos)) {
				notifyGreenhouseRequired(serverPlayer, serverLevel.getGameTime());
			}
			return InteractionResult.PASS;
		});
	}

	private static boolean isCropSeedOrSapling(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		if (stack.is(Items.BONE_MEAL)) {
			return true;
		}
		if (stack.getItem() instanceof BlockItem blockItem) {
			Block block = blockItem.getBlock();
			return block instanceof CropBlock || block instanceof SaplingBlock;
		}
		return false;
	}

	/**
	 * Returns true when any solid or glass greenhouse roof shields the plant above {@code pos}.
	 */
	public static boolean hasGreenhouseRoof(Level level, BlockPos pos) {
		if (level == null || pos == null) {
			return false;
		}
		if (!level.canSeeSky(pos)) {
			return true;
		}
		int maxCheckY = Math.min(level.getMaxBuildHeight() - 1, pos.getY() + 24);
		for (int y = pos.getY() + 1; y <= maxCheckY; y++) {
			BlockPos check = new BlockPos(pos.getX(), y, pos.getZ());
			BlockState state = level.getBlockState(check);
			if (state.isSolidRender(level, check) || isGreenhouseGlass(state)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isGreenhouseGlass(BlockState state) {
		return state.getBlock() instanceof TransparentBlock
			|| state.is(BlockTags.IMPERMEABLE)
			|| state.is(ModBlocks.LEADED_GLASS)
			|| state.is(ModBlocks.REINFORCED_VIEWPORT_GLASS);
	}

	/**
	 * Evaluates whether a plant at {@code pos} cannot grow due to exposed solar/alien sky hazards.
	 */
	public static boolean shouldBlockCropGrowth(ServerLevel level, BlockPos pos) {
		if (level == null || pos == null) {
			return false;
		}
		boolean exposed = !hasGreenhouseRoof(level, pos);
		if (!exposed) {
			return false;
		}
		ResourceLocation dimId = level.dimension().location();
		CollapsePhase earthPhase = CollapsePhase.STABLE;
		boolean marsRedGiantActive = false;

		if (level.dimension().equals(Level.OVERWORLD)) {
			long day = Math.max(0L, level.getDayTime() / TICKS_PER_DAY);
			earthPhase = SolarInstabilityCalculator.determinePhase(day, ModConfig.get());
		} else if ("mars".equals(dimId.getPath()) || (!ModConfig.get().marsTerraformingTestMode() && SpaceCompatManager.get().isMars(level))) {
			marsRedGiantActive = MarsTerraformingState.get(level).isRedGiantActive();
		}

		StellarStage stellarStage = level.getServer() != null
			? StellarEngineeringState.get(level.getServer()).stage()
			: StellarStage.DYING_RED_GIANT;

		return ExoNutritionRules.isHarshCropEnvironment(dimId, earthPhase, marsRedGiantActive, true, stellarStage);
	}

	/**
	 * Invoked from CropGrowthMixin/SaplingGrowthMixin on random ticks in harsh exposed skies:
	 * halts growth and occasionally regresses/wilts unprotected crops to reinforce enclosed greenhouses.
	 */
	public static boolean handleHarshRandomTick(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
		if (!shouldBlockCropGrowth(level, pos)) {
			return false;
		}
		if (random.nextInt(5) == 0) {
			if (state.getBlock() instanceof CropBlock crop) {
				int age = crop.getAge(state);
				if (age > 0) {
					level.setBlock(pos, crop.getStateForAge(age - 1), Block.UPDATE_CLIENTS);
				} else if (level.getBlockState(pos.below()).is(Blocks.FARMLAND)) {
					level.setBlock(pos.below(), Blocks.COARSE_DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
					level.destroyBlock(pos, false);
				}
			}
			level.sendParticles(
				ParticleTypes.SMOKE,
				pos.getX() + 0.5,
				pos.getY() + 0.35,
				pos.getZ() + 0.5,
				3,
				0.2,
				0.15,
				0.2,
				0.01
			);
		}
		return true;
	}

	public static void notifyGreenhouseRequired(ServerPlayer player, long gameTime) {
		long prev = LAST_HINT_TICK.getOrDefault(player.getUUID(), Long.MIN_VALUE);
		if (gameTime - prev < 60L) {
			return;
		}
		LAST_HINT_TICK.put(player.getUUID(), gameTime);
		player.displayClientMessage(
			Component.translatable("message.galacticpurpose.crop_needs_greenhouse")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
			true
		);
	}
}
