package com.galacticpurpose.item;

import com.galacticpurpose.block.WormholeCoreBlockEntity;
import com.galacticpurpose.entity.WormholeDroneEntity;
import com.galacticpurpose.wormhole.WormholeState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Deploys an autonomous Wormhole Cargo, Survey & Outpost-Builder Drone compatible with 7x5x7 Personal Wormhole Relays.
 */
public class WormholeDroneItem extends Item {
	public WormholeDroneItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		BlockPos clicked = ctx.getClickedPos();
		Player player = ctx.getPlayer();
		ItemStack stack = ctx.getItemInHand();
		if (level instanceof ServerLevel sl) {
			BlockPos spawnPos = clicked.relative(ctx.getClickedFace());
			WormholeDroneEntity drone = WormholeDroneEntity.spawnAt(
				sl,
				spawnPos.getX() + 0.5,
				spawnPos.getY() + 0.25,
				spawnPos.getZ() + 0.5,
				player != null ? player.getUUID() : null
			);
			sl.playSound(null, spawnPos, SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 0.8f, 1.4f);
			if (player == null || !player.isCreative()) {
				stack.shrink(1);
			}
			// If deployed directly onto an OPEN Wormhole Core, dispatch immediately!
			if (sl.getBlockEntity(clicked) instanceof WormholeCoreBlockEntity core
				&& core.wormholeState() == WormholeState.OPEN
				&& player instanceof ServerPlayer sp) {
				drone.tryDispatchToCore(sl, clicked, sp);
			} else if (player != null) {
				player.displayClientMessage(
					Component.translatable("message.galacticpurpose.drone_deployed").withStyle(ChatFormatting.AQUA),
					true
				);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.galacticpurpose.wormhole_drone_1").withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("tooltip.galacticpurpose.wormhole_drone_2").withStyle(ChatFormatting.GRAY));
	}
}
