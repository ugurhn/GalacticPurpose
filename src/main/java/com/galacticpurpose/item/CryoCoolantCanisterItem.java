package com.galacticpurpose.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Pressurized liquid-helium / cryo-coolant canister engineered for cooling high-energy Wormhole Stabilizers
 * and Aether Reactors cleanly and realistically.
 */
public class CryoCoolantCanisterItem extends Item {
	public static final int WORMHOLE_COOLANT_VALUE = 450;
	public static final int REACTOR_COOLANT_TICKS = 3_200;

	public CryoCoolantCanisterItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.galacticpurpose.cryo_coolant_1", WORMHOLE_COOLANT_VALUE)
			.withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("tooltip.galacticpurpose.cryo_coolant_2")
			.withStyle(ChatFormatting.GRAY));
	}
}
