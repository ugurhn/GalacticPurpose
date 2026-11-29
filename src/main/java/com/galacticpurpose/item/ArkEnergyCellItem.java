package com.galacticpurpose.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import team.reborn.energy.api.base.SimpleEnergyItem;

import java.util.List;

/**
 * High-capacity Sanctuary Ark Titanium + Aetherium portable energy cell (2,500,000 RF, 25,000 RF/t).
 * Compatible with all Galactic Purpose suits, machines, and third-party Fabric Energy equipment.
 */
public class ArkEnergyCellItem extends Item implements SimpleEnergyItem {
	public static final long CAPACITY = 25_000_000L;
	public static final long MAX_IO = 2_500_000L;

	public ArkEnergyCellItem(Properties properties) {
		super(properties.stacksTo(1).rarity(Rarity.RARE));
	}

	@Override
	public long getEnergyCapacity(ItemStack stack) {
		return CAPACITY;
	}

	@Override
	public long getEnergyMaxInput(ItemStack stack) {
		return MAX_IO;
	}

	@Override
	public long getEnergyMaxOutput(ItemStack stack) {
		return MAX_IO;
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return getStoredEnergy(stack) > 0L;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		double frac = Math.min(1.0, Math.max(0.0, getStoredEnergy(stack) / (double) CAPACITY));
		return Math.round((float) (frac * 13.0));
	}

	@Override
	public int getBarColor(ItemStack stack) {
		float frac = Mth.clamp((float) (getStoredEnergy(stack) / (double) CAPACITY), 0.0f, 1.0f);
		return Mth.hsvToRgb(0.55f - (1.0f - frac) * 0.40f, 0.90f, 1.0f);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		long stored = getStoredEnergy(stack);
		tooltip.add(Component.translatable("tooltip.galacticpurpose.energy_stored", stored, CAPACITY)
			.withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("tooltip.galacticpurpose.ark_energy_cell")
			.withStyle(ChatFormatting.GOLD));
	}
}
