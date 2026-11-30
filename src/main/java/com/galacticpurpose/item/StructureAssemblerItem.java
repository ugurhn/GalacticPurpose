package com.galacticpurpose.item;

import com.galacticpurpose.wormhole.WormholeAssemblerCalculator;
import com.galacticpurpose.wormhole.WormholeMultiblockValidator;
import com.galacticpurpose.wormhole.WormholeTier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Automated Wormhole Structure Assembler Wrench:
 * - Shift+Right-click anywhere (or Right-click air) toggles target tier: Personal (7x5x7) / Colossal (45x41x45).
 * - Right-click a Wormhole Core repeatedly to pull required blocks from your inventory, assemble the next
 *   step in place, flag any obstructing blocks with exact coordinates, and summarize remaining materials in chat.
 */
public class StructureAssemblerItem extends Item {
	private static final String TAG_TIER = "TargetTier";
	private static BiConsumer<BlockPos, WormholeTier> clientHologramStarter = (pos, tier) -> {};

	public StructureAssemblerItem(Properties properties) {
		super(properties);
	}

	public static void setClientHologramStarter(BiConsumer<BlockPos, WormholeTier> starter) {
		clientHologramStarter = starter;
	}

	public static void showClientPreview(BlockPos corePos, ItemStack stack) {
		clientHologramStarter.accept(corePos, getTargetTier(stack));
	}

	public static WormholeTier getTargetTier(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) {
			return WormholeTier.PERSONAL;
		}
		CompoundTag tag = data.copyTag();
		return tag.contains(TAG_TIER) ? WormholeTier.byOrdinal(tag.getInt(TAG_TIER)) : WormholeTier.PERSONAL;
	}

	public static WormholeTier toggleTargetTier(ItemStack stack, Player player) {
		WormholeTier next = getTargetTier(stack) == WormholeTier.PERSONAL
			? WormholeTier.COLOSSAL
			: WormholeTier.PERSONAL;
		CompoundTag tag = new CompoundTag();
		tag.putInt(TAG_TIER, next.ordinal());
		CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
		if (player != null) {
			player.displayClientMessage(
				Component.translatable(
					"message.galacticpurpose.assembler_mode",
					Component.translatable(next.translationKey()),
					WormholeMultiblockValidator.getRequiredBlueprint(next).size()
				).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				true
			);
			player.playNotifySound(SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.7f, 1.25f);
		}
		return next;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		// Mode switching ONLY on Shift + Right-Click while looking into the air (never on accidental clicks!)
		if (!player.isShiftKeyDown()) {
			return InteractionResultHolder.pass(stack);
		}
		if (!level.isClientSide) {
			toggleTargetTier(stack, player);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		// Never switch mode when clicking a block — block interactions assemble the targeted core!
		return InteractionResult.PASS;
	}

	public static boolean assembleShipyard(
		Level level,
		BlockPos consolePos,
		net.minecraft.core.Direction consoleFacing,
		Player player
	) {
		boolean creative = player != null && player.isCreative();
		net.minecraft.core.Direction facing = (consoleFacing != null && consoleFacing.getAxis().isHorizontal())
			? consoleFacing
			: net.minecraft.core.Direction.NORTH;
		net.minecraft.core.Direction back = facing.getOpposite();
		net.minecraft.core.Direction right = facing.getClockWise();
		// Clear replaceable foliage (and obstructing terrain in Creative) inside the 7x5x7 open hangar bay
		for (int depth = 1; depth <= 7; depth++) {
			for (int side = -3; side <= 3; side++) {
				int dx = back.getStepX() * depth + right.getStepX() * side;
				int dz = back.getStepZ() * depth + right.getStepZ() * side;
				for (int dy = 1; dy <= 5; dy++) {
					BlockPos p = consolePos.offset(dx, dy, dz);
					BlockState cur = level.getBlockState(p);
					if (!cur.isAir() && (cur.canBeReplaced() || (creative && isCreativeClearable(level, p, cur)))) {
						level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					}
				}
			}
		}
		return assemblePowerMultiblock(
			level,
			consolePos,
			player,
			com.galacticpurpose.power.PowerMultiblockValidator.buildShipyardLayout(facing),
			"block.galacticpurpose.starship_workbench"
		);
	}

	private static boolean isCreativeClearable(Level level, BlockPos pos, BlockState state) {
		if (state.getDestroySpeed(level, pos) < 0.0f) {
			return false; // Never overwrite bedrock / unbreakable blocks
		}
		return level.getBlockEntity(pos) == null; // Preserve existing machines/chests/controllers
	}

	public static boolean assemblePowerMultiblock(
		Level level,
		BlockPos corePos,
		Player player,
		List<com.galacticpurpose.power.PowerMultiblockValidator.BlockRequirement> layout,
		String structureNameKey
	) {
		int satisfied = 0;
		int placed = 0;
		int maxBatch = 128;
		int obstructions = 0;
		BlockPos firstObsPos = null;
		Block firstObsBlock = null;
		Map<Block, Integer> remaining = new LinkedHashMap<>();
		boolean creative = player != null && player.isCreative();

		for (var req : layout) {
			BlockPos targetPos = corePos.offset(req.dx(), req.dy(), req.dz());
			BlockState cur = level.getBlockState(targetPos);
			if (cur.is(req.block())) {
				satisfied++;
				continue;
			}
			boolean obstructed = !cur.isAir() && !cur.canBeReplaced();
			if (obstructed && !(creative && isCreativeClearable(level, targetPos, cur))) {
				obstructions++;
				if (firstObsPos == null) {
					firstObsPos = targetPos;
					firstObsBlock = cur.getBlock();
				}
				continue;
			}
			if (placed < maxBatch && (creative || consumeBlockItem(player, req.block()))) {
				level.setBlock(targetPos, req.block().defaultBlockState(), Block.UPDATE_ALL);
				placed++;
				satisfied++;
				if (level instanceof ServerLevel sl) {
					sl.sendParticles(
						ParticleTypes.ELECTRIC_SPARK,
						targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5,
						6, 0.35, 0.35, 0.35, 0.05
					);
				}
				level.playSound(null, targetPos, req.block().defaultBlockState().getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.75f, 1.12f);
			} else {
				remaining.merge(req.block(), 1, Integer::sum);
			}
		}

		if (satisfied >= layout.size()) {
			level.playSound(null, corePos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.3f, 1.25f);
			if (level instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.END_ROD, corePos.getX() + 0.5, corePos.getY() + 1.0, corePos.getZ() + 0.5, 24, 1.4, 1.4, 1.4, 0.08);
			}
			if (player != null) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.assembler_complete", Component.translatable(structureNameKey))
						.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
					false
				);
			}
			return true;
		}

		if (player != null) {
			player.displayClientMessage(
				Component.translatable(
					"message.galacticpurpose.assembler_progress",
					Component.translatable(structureNameKey),
					satisfied,
					layout.size(),
					placed
				).withStyle(placed > 0 ? ChatFormatting.AQUA : ChatFormatting.YELLOW),
				false
			);
			if (obstructions > 0 && firstObsPos != null && firstObsBlock != null) {
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.assembler_obstruction",
						obstructions,
						firstObsBlock.getName(),
						firstObsPos.getX(), firstObsPos.getY(), firstObsPos.getZ()
					).withStyle(ChatFormatting.RED),
					false
				);
			}
			if (!remaining.isEmpty()) {
				MutableComponent summary = Component.translatable("message.galacticpurpose.assembler_needed_prefix")
					.withStyle(placed == 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY);
				boolean firstEntry = true;
				for (Map.Entry<Block, Integer> entry : remaining.entrySet()) {
					int need = entry.getValue();
					int have = creative ? need : countBlockItem(player, entry.getKey());
					if (!firstEntry) {
						summary.append(Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY));
					}
					firstEntry = false;
					ChatFormatting col = have >= need ? ChatFormatting.GREEN : (have > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED);
					summary.append(Component.literal(need + "x ").withStyle(col))
						.append(entry.getKey().getName().copy().withStyle(col))
						.append(Component.literal(creative ? "" : " (" + have + ")").withStyle(ChatFormatting.DARK_GRAY));
				}
				player.displayClientMessage(summary, false);
			}
		}
		return placed > 0;
	}

	/**
	 * Step-by-step inventory auto-assembler for the 7x7x7 Ultimate MHD Aether Reactor centered on {@code corePos}.
	 * Places up to 48 outer shell & internal superconducting coil blocks per click and flags any obstructing blocks
	 * (including inside the hollow 5x5x5 plasma chamber!).
	 */
	public static boolean assembleAetherReactor(Level level, BlockPos corePos, Player player) {
		int totalSolid = 0;
		int satisfied = 0;
		int placed = 0;
		int maxBatch = 48;
		int obstructions = 0;
		BlockPos firstObsPos = null;
		Block firstObsBlock = null;
		Map<Block, Integer> remaining = new LinkedHashMap<>();
		boolean creative = player != null && player.isCreative();

		for (int dy = -3; dy <= 3; dy++) {
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					if (dx == 0 && dy == 0 && dz == 0) {
						continue;
					}
					BlockPos targetPos = corePos.offset(dx, dy, dz);
					BlockState cur = level.getBlockState(targetPos);
					Block expected = com.galacticpurpose.reactor.AetherReactorValidator.defaultBlockForRole(dx, dy, dz);
					if (expected == null) {
						// Required hollow interior plasma chamber air
						if (!cur.isAir()) {
							if (creative && cur.canBeReplaced()) {
								level.setBlock(targetPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
							} else {
								obstructions++;
								if (firstObsPos == null) {
									firstObsPos = targetPos;
									firstObsBlock = cur.getBlock();
								}
							}
						}
						continue;
					}
					totalSolid++;
					if (com.galacticpurpose.reactor.AetherReactorValidator.matchesExpectedRole(dx, dy, dz, cur)) {
						satisfied++;
						continue;
					}
					if (!cur.isAir() && !cur.canBeReplaced()) {
						obstructions++;
						if (firstObsPos == null) {
							firstObsPos = targetPos;
							firstObsBlock = cur.getBlock();
						}
						continue;
					}
					if (placed < maxBatch && (creative || consumeBlockItem(player, expected))) {
						level.setBlock(targetPos, expected.defaultBlockState(), Block.UPDATE_ALL);
						placed++;
						satisfied++;
						if (level instanceof ServerLevel sl) {
							sl.sendParticles(
								ParticleTypes.ELECTRIC_SPARK,
								targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5,
								5, 0.35, 0.35, 0.35, 0.05
							);
						}
						level.playSound(null, targetPos, expected.defaultBlockState().getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.72f, 1.15f);
					} else {
						remaining.merge(expected, 1, Integer::sum);
					}
				}
			}
		}

		if (satisfied >= totalSolid && obstructions == 0
			&& com.galacticpurpose.reactor.AetherReactorValidator.validate(level, corePos).valid()) {
			level.playSound(null, corePos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.35f, 1.25f);
			if (level instanceof ServerLevel sl) {
				sl.sendParticles(ParticleTypes.END_ROD, corePos.getX() + 0.5, corePos.getY() + 0.5, corePos.getZ() + 0.5, 28, 2.2, 2.2, 2.2, 0.08);
			}
			if (player != null) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.assembler_complete", Component.translatable("block.galacticpurpose.aether_reactor_core"))
						.withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
					false
				);
			}
			return true;
		}

		if (player != null) {
			player.displayClientMessage(
				Component.translatable(
					"message.galacticpurpose.assembler_progress",
					Component.translatable("block.galacticpurpose.aether_reactor_core"),
					satisfied,
					totalSolid,
					placed
				).withStyle(placed > 0 ? ChatFormatting.AQUA : ChatFormatting.YELLOW),
				false
			);
			if (obstructions > 0 && firstObsPos != null && firstObsBlock != null) {
				player.displayClientMessage(
					Component.translatable(
						"message.galacticpurpose.assembler_obstruction",
						obstructions,
						firstObsBlock.getName(),
						firstObsPos.getX(), firstObsPos.getY(), firstObsPos.getZ()
					).withStyle(ChatFormatting.RED),
					false
				);
			}
			if (!remaining.isEmpty()) {
				MutableComponent summary = Component.translatable("message.galacticpurpose.assembler_needed_prefix")
					.withStyle(placed == 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY);
				boolean firstEntry = true;
				for (Map.Entry<Block, Integer> entry : remaining.entrySet()) {
					int need = entry.getValue();
					int have = creative ? need : countBlockItem(player, entry.getKey());
					if (!firstEntry) {
						summary.append(Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY));
					}
					firstEntry = false;
					ChatFormatting col = have >= need ? ChatFormatting.GREEN : (have > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED);
					summary.append(Component.literal(need + "x ").withStyle(col))
						.append(entry.getKey().getName().copy().withStyle(col))
						.append(Component.literal(creative ? "" : " (" + have + ")").withStyle(ChatFormatting.DARK_GRAY));
				}
				player.displayClientMessage(summary, false);
			}
		}
		return placed > 0;
	}

	public static boolean assembleOnCore(Level level, BlockPos corePos, Player player, ItemStack stack) {
		WormholeTier tier = getTargetTier(stack);
		WormholeAssemblerCalculator.ScanResult preScan = WormholeAssemblerCalculator.scan(level, corePos, tier);

		// Auto-orient any already-placed stabilizer pylons to face inward without consuming items
		for (WormholeMultiblockValidator.StructureBlockSpec spec : WormholeMultiblockValidator.getRequiredBlueprint(tier)) {
			BlockPos p = corePos.offset(spec.offset());
			BlockState cur = level.getBlockState(p);
			if (cur.is(spec.targetState().getBlock()) && !cur.equals(spec.targetState())) {
				level.setBlock(p, spec.targetState(), Block.UPDATE_ALL);
			}
		}

		if (preScan.isComplete()) {
			notifyComplete(level, corePos, player, tier);
			return true;
		}

		int maxBatch = WormholeAssemblerCalculator.batchSizeFor(tier);
		int placed = 0;
		Map<Block, Integer> missingInInv = new LinkedHashMap<>();

		for (WormholeMultiblockValidator.StructureBlockSpec spec : preScan.buildableSlots()) {
			if (placed >= maxBatch) {
				break;
			}
			Block block = spec.targetState().getBlock();
			boolean creative = player != null && player.isCreative();
			if (creative || consumeBlockItem(player, block)) {
				BlockPos targetPos = corePos.offset(spec.offset());
				level.setBlock(targetPos, spec.targetState(), Block.UPDATE_ALL);
				placed++;
				if (level instanceof ServerLevel serverLevel) {
					serverLevel.sendParticles(
						ParticleTypes.ELECTRIC_SPARK,
						targetPos.getX() + 0.5,
						targetPos.getY() + 0.5,
						targetPos.getZ() + 0.5,
						8,
						0.35,
						0.35,
						0.35,
						0.05
					);
				}
				level.playSound(
					null,
					targetPos,
					spec.targetState().getSoundType().getPlaceSound(),
					SoundSource.BLOCKS,
					0.85f,
					1.12f
				);
			} else {
				missingInInv.merge(block, 1, Integer::sum);
			}
		}

		WormholeAssemblerCalculator.ScanResult afterScan = WormholeAssemblerCalculator.scan(level, corePos, tier);
		if (afterScan.isComplete()) {
			notifyComplete(level, corePos, player, tier);
			return true;
		}

		if (player != null) {
			sendStatusReport(player, afterScan, placed, !missingInInv.isEmpty() && placed == 0);
		}
		return placed > 0;
	}

	private static void notifyComplete(Level level, BlockPos corePos, Player player, WormholeTier tier) {
		level.playSound(null, corePos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.3f, 1.25f);
		if (level instanceof ServerLevel serverLevel) {
			serverLevel.sendParticles(
				ParticleTypes.END_ROD,
				corePos.getX() + 0.5,
				corePos.getY() + 0.5,
				corePos.getZ() + 0.5,
				24,
				1.2,
				1.2,
				1.2,
				0.08
			);
		}
		if (player != null) {
			player.displayClientMessage(
				Component.translatable(
					"message.galacticpurpose.assembler_complete",
					Component.translatable(tier.translationKey())
				).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
				false
			);
		}
	}

	private static void sendStatusReport(
		Player player,
		WormholeAssemblerCalculator.ScanResult scan,
		int placedNow,
		boolean outOfInventoryItems
	) {
		player.displayClientMessage(
			Component.translatable(
				"message.galacticpurpose.assembler_progress",
				Component.translatable(scan.tier().translationKey()),
				scan.alreadySatisfied(),
				scan.totalRequired(),
				placedNow
			).withStyle(placedNow > 0 ? ChatFormatting.AQUA : ChatFormatting.YELLOW),
			false
		);

		if (!scan.obstructions().isEmpty()) {
			List<WormholeAssemblerCalculator.Obstruction> obs = scan.obstructions();
			WormholeAssemblerCalculator.Obstruction first = obs.get(0);
			player.displayClientMessage(
				Component.translatable(
					"message.galacticpurpose.assembler_obstruction",
					obs.size(),
					first.existingBlock().getName(),
					first.worldPos().getX(),
					first.worldPos().getY(),
					first.worldPos().getZ()
				).withStyle(ChatFormatting.RED),
				false
			);
		}

		if (!scan.remainingMaterialCounts().isEmpty()) {
			MutableComponent summary = Component.translatable("message.galacticpurpose.assembler_needed_prefix")
				.withStyle(outOfInventoryItems ? ChatFormatting.GOLD : ChatFormatting.GRAY);
			boolean firstEntry = true;
			for (Map.Entry<Block, Integer> entry : scan.remainingMaterialCounts().entrySet()) {
				Block block = entry.getKey();
				int need = entry.getValue();
				int have = player.isCreative() ? need : countBlockItem(player, block);
				if (!firstEntry) {
					summary.append(Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY));
				}
				firstEntry = false;
				ChatFormatting col = have >= need
					? ChatFormatting.GREEN
					: (have > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED);
				summary.append(Component.literal(need + "x ").withStyle(col))
					.append(block.getName().copy().withStyle(col))
					.append(Component.literal(player.isCreative() ? "" : " (" + have + ")").withStyle(ChatFormatting.DARK_GRAY));
			}
			player.displayClientMessage(summary, false);
		}
	}

	public static int countBlockItem(Player player, Block block) {
		if (player == null) {
			return 0;
		}
		Item targetItem = block.asItem();
		int total = 0;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack slot = player.getInventory().getItem(i);
			if (slot.is(targetItem)) {
				total += slot.getCount();
			}
		}
		return total;
	}

	public static boolean consumeBlockItem(Player player, Block block) {
		if (player == null) {
			return false;
		}
		Item targetItem = block.asItem();
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack slot = player.getInventory().getItem(i);
			if (slot.is(targetItem) && slot.getCount() > 0) {
				slot.shrink(1);
				return true;
			}
		}
		return false;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		WormholeTier tier = getTargetTier(stack);
		tooltip.add(Component.translatable(
			"tooltip.galacticpurpose.structure_assembler_mode",
			Component.translatable(tier.translationKey())
		).withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("tooltip.galacticpurpose.structure_assembler_hint_1")
			.withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("tooltip.galacticpurpose.structure_assembler_hint_2")
			.withStyle(ChatFormatting.DARK_GRAY));
	}
}
