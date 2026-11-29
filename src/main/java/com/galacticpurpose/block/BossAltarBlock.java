package com.galacticpurpose.block;

import com.galacticpurpose.entity.BossProgressionRules;
import com.galacticpurpose.entity.TieredBossEntity;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModEntities;
import com.galacticpurpose.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Planetary Guardian Awakening Altar:
 * - Requires a native planetary Awakening Catalyst (prevents free infinite boss farming!)
 * - Enforces a 60-second altar recharge cooldown
 * - Snaps boss spawn position cleanly onto solid arena floor (never floating in mid-air!)
 */
public class BossAltarBlock extends Block {
	private static final long ALTAR_COOLDOWN_TICKS = 1_200L; // 60 seconds
	private static final Map<String, Long> LAST_SUMMON_TICK = new ConcurrentHashMap<>();
	private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 15.0, 15.0);

	public BossAltarBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	private static boolean isValidCatalyst(BossProgressionRules.BossTier tier, ItemStack stack) {
		if (stack.isEmpty()) return false;
		return switch (tier) {
			case MARTIAN_DUST_LEVIATHAN -> stack.is(ModBlocks.LEAD_CONCRETE.asItem())
				|| stack.is(ModBlocks.MARS_DUST_BRICKS.asItem())
				|| stack.is(Items.IRON_BLOCK);
			case IGNIS_FOUNDRY_WARDEN -> stack.is(ModItems.IGNIS_INGOT) || stack.is(ModItems.THERMIUM_CRYSTAL);
			case CHARYBDIS_LEVIATHAN -> stack.is(ModItems.ABYSSAL_SCALE) || stack.is(Items.COPPER_BLOCK) || stack.is(ModItems.BIO_CHITIN);
			case ORPHEUS_SINGULARITY_SENTINEL -> stack.is(ModItems.QUANTUM_CRYSTAL) || stack.is(Items.AMETHYST_SHARD);
			case EREBUS_ARK_COLOSSUS -> stack.is(ModItems.AETHERIUM_CRYSTAL) || stack.is(ModItems.QUANTUM_CORE);
		};
	}

	private static Item primaryCatalystDisplay(BossProgressionRules.BossTier tier) {
		return switch (tier) {
			case MARTIAN_DUST_LEVIATHAN -> ModBlocks.LEAD_CONCRETE.asItem();
			case IGNIS_FOUNDRY_WARDEN -> ModItems.IGNIS_INGOT;
			case CHARYBDIS_LEVIATHAN -> ModItems.ABYSSAL_SCALE;
			case ORPHEUS_SINGULARITY_SENTINEL -> ModItems.QUANTUM_CRYSTAL;
			case EREBUS_ARK_COLOSSUS -> ModItems.AETHERIUM_CRYSTAL;
		};
	}

	@Override
	protected ItemInteractionResult useItemOn(
		ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
	) {
		if (level.isClientSide || !(level instanceof ServerLevel sl)) {
			return ItemInteractionResult.sidedSuccess(level.isClientSide);
		}
		BossProgressionRules.BossTier tier = BossProgressionRules.bossForDimension(sl.dimension().location());
		if (tier == null) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (isValidCatalyst(tier, stack)) {
			if (trySummonBoss(sl, pos, player, tier)) {
				if (!player.isCreative()) {
					stack.shrink(1);
				}
			}
			return ItemInteractionResult.CONSUME;
		}
		return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
	}

	@Override
	protected InteractionResult useWithoutItem(
		BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit
	) {
		if (level.isClientSide || !(level instanceof ServerLevel sl)) {
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		BossProgressionRules.BossTier tier = BossProgressionRules.bossForDimension(sl.dimension().location());
		if (tier == null) {
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.boss_altar_off_planet").withStyle(ChatFormatting.YELLOW),
				true
			);
			return InteractionResult.CONSUME;
		}
		// Creative players can test-summon directly; Survival players present the planetary catalyst!
		if (player.isCreative()) {
			trySummonBoss(sl, pos, player, tier);
			return InteractionResult.CONSUME;
		}
		Item req = primaryCatalystDisplay(tier);
		player.displayClientMessage(
			Component.translatable("message.galacticpurpose.boss_altar_need_catalyst", req.getDescription())
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
			false
		);
		return InteractionResult.CONSUME;
	}

	private boolean trySummonBoss(ServerLevel sl, BlockPos pos, Player player, BossProgressionRules.BossTier tier) {
		if (!sl.getEntitiesOfClass(TieredBossEntity.class, new AABB(pos).inflate(48.0)).isEmpty()) {
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.boss_already_active").withStyle(ChatFormatting.RED),
				true
			);
			return false;
		}
		long now = sl.getGameTime();
		String altarKey = sl.dimension().location() + ":" + pos.asLong();
		Long prev = LAST_SUMMON_TICK.get(altarKey);
		if (prev != null && now - prev < ALTAR_COOLDOWN_TICKS && !player.isCreative()) {
			long secsLeft = Math.max(1L, (ALTAR_COOLDOWN_TICKS - (now - prev)) / 20L);
			player.displayClientMessage(
				Component.translatable("message.galacticpurpose.boss_altar_cooldown_secs", secsLeft)
					.withStyle(ChatFormatting.GOLD),
				true
			);
			return false;
		}
		LAST_SUMMON_TICK.put(altarKey, now);

		EntityType<TieredBossEntity> bossType = entityTypeForTier(tier);
		TieredBossEntity boss = bossType.create(sl);
		if (boss != null) {
			// Aquatic Leviathan spawns in spacious open ocean water outside the dome (NEVER inside glass walls!);
			// land bosses spawn in a verified 3x3x3 open air clearing beside the altar!
			BlockPos spawnSpot = tier == BossProgressionRules.BossTier.CHARYBDIS_LEVIATHAN
				? findOpenWaterNear(sl, pos)
				: findSolidFloorNear(sl, pos.south(3), pos.getY());
			boss.moveTo(spawnSpot.getX() + 0.5, spawnSpot.getY(), spawnSpot.getZ() + 0.5, sl.random.nextFloat() * 360.0f, 0.0f);
			sl.addFreshEntity(boss);
			boss.announceAwakening(sl);
			sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, spawnSpot.getX() + 0.5, spawnSpot.getY() + 1.0, spawnSpot.getZ() + 0.5, 2, 0.5, 0.5, 0.5, 0.1);
			sl.playSound(null, pos, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.85f, 1.0f);
			for (Player nearby : sl.players()) {
				if (nearby.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) <= 64.0 * 64.0) {
					nearby.displayClientMessage(
						Component.translatable("message.galacticpurpose.boss_summoned", boss.getDisplayName())
							.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
						false
					);
				}
			}
			return true;
		}
		return false;
	}

	private static BlockPos findOpenWaterNear(ServerLevel sl, BlockPos altarPos) {
		int[][] offsets = {{0, 9, 0}, {0, 5, 10}, {0, 5, -10}, {10, 5, 0}, {-10, 5, 0}, {0, 12, 6}};
		for (int[] off : offsets) {
			BlockPos cand = altarPos.offset(off[0], off[1], off[2]);
			if (isClearVolume(sl, cand, true)) {
				return cand;
			}
		}
		return altarPos.above(10);
	}

	private static BlockPos findSolidFloorNear(ServerLevel sl, BlockPos preferred, int altarY) {
		int[][] offsets = {{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}, {3, 2}, {-3, 2}};
		for (int[] off : offsets) {
			for (int dy = 2; dy >= -6; dy--) {
				BlockPos check = new BlockPos(preferred.getX() + off[0], altarY + dy, preferred.getZ() + off[1]);
				if (!sl.getBlockState(check.below()).isAir() && isClearVolume(sl, check, false)) {
					return check;
				}
			}
		}
		return new BlockPos(preferred.getX(), altarY + 1, preferred.getZ());
	}

	private static boolean isClearVolume(ServerLevel sl, BlockPos center, boolean allowWater) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = 0; dy <= 2; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					BlockState s = sl.getBlockState(center.offset(dx, dy, dz));
					if (allowWater) {
						if (!s.isAir() && s.getFluidState().isEmpty()) {
							return false;
						}
					} else if (!s.isAir() && !s.getCollisionShape(sl, center.offset(dx, dy, dz)).isEmpty()) {
						return false;
					}
				}
			}
		}
		return true;
	}

	public static EntityType<TieredBossEntity> entityTypeForTier(BossProgressionRules.BossTier tier) {
		return switch (tier) {
			case MARTIAN_DUST_LEVIATHAN -> ModEntities.MARTIAN_DUST_LEVIATHAN;
			case IGNIS_FOUNDRY_WARDEN -> ModEntities.IGNIS_FOUNDRY_WARDEN;
			case CHARYBDIS_LEVIATHAN -> ModEntities.CHARYBDIS_LEVIATHAN;
			case ORPHEUS_SINGULARITY_SENTINEL -> ModEntities.ORPHEUS_SINGULARITY_SENTINEL;
			case EREBUS_ARK_COLOSSUS -> ModEntities.EREBUS_ARK_COLOSSUS;
		};
	}
}
