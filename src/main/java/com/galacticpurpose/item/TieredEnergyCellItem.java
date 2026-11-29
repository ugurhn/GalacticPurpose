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
 * Reusable high-capacity portable energy cell supporting tiered RF capacities & rapid transfers
 * (Ignis 2M RF, Quantum 10M RF, etc.) compatible with all Fabric Energy API machines & cables.
 */
public class TieredEnergyCellItem extends Item implements SimpleEnergyItem {
	private final long capacity;
	private final long maxIo;
	private final String tooltipKey;
	private final ChatFormatting accentColor;

	public TieredEnergyCellItem(long capacity, long maxIo, String tooltipKey, ChatFormatting accentColor, Rarity rarity) {
		super(new Item.Properties().stacksTo(1).rarity(rarity));
		this.capacity = capacity;
		this.maxIo = maxIo;
		this.tooltipKey = tooltipKey;
		this.accentColor = accentColor;
	}

	@Override
	public long getEnergyCapacity(ItemStack stack) {
		return this.capacity;
	}

	@Override
	public long getEnergyMaxInput(ItemStack stack) {
		return this.maxIo;
	}

	@Override
	public long getEnergyMaxOutput(ItemStack stack) {
		return this.maxIo;
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return getStoredEnergy(stack) > 0L;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		double frac = Math.min(1.0, Math.max(0.0, getStoredEnergy(stack) / (double) this.capacity));
		return Math.round((float) (frac * 13.0));
	}

	@Override
	public int getBarColor(ItemStack stack) {
		float frac = Mth.clamp((float) (getStoredEnergy(stack) / (double) this.capacity), 0.0f, 1.0f);
		return Mth.hsvToRgb(0.54f - (1.0f - frac) * 0.40f, 0.90f, 1.0f);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		long stored = getStoredEnergy(stack);
		tooltip.add(Component.translatable("tooltip.galacticpurpose.energy_stored", stored, this.capacity)
			.withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable(this.tooltipKey).withStyle(this.accentColor));
	}
}
