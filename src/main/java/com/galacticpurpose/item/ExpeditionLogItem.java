package com.galacticpurpose.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * Recoverable expedition black-box archive recording crew logs and Precursor Ark transmissions.
 * Opens the sci-fi Black-Box Tablet reader on the client!
 */
public class ExpeditionLogItem extends Item {
	private static IntConsumer clientOpener;
	private final int logNumber;

	public ExpeditionLogItem(int logNumber, Properties properties) {
		super(properties);
		this.logNumber = logNumber;
	}

	public static void setClientOpener(IntConsumer opener) {
		clientOpener = opener;
	}

	public int logNumber() {
		return this.logNumber;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide) {
			if (clientOpener != null) {
				clientOpener.accept(this.logNumber);
			}
		} else {
			level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.0f);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("lore.galacticpurpose.log" + this.logNumber + ".title").withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable("tooltip.galacticpurpose.expedition_log_hint").withStyle(ChatFormatting.DARK_AQUA));
	}
}
