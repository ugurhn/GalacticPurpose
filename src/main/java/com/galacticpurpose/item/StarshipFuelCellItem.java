package com.galacticpurpose.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Tiered planetary propellant canister powering Horizon Lander launches, orbital burns,
 * and Multiblock Fuel Turbine power generators:
 * - Tier 1 (Earth): Refined Kerosene Cell (+250 Fuel)
 * - Tier 2 (Mars): Starship Bio-Fuel Cell (+1000 Fuel)
 * - Tier 3 (Erebus): High-Energy Plasma Fuel Cell (+2000 Fuel)
 * - Tier 4 (Sanctuary): Aether Propellant Cell (+4000 Fuel)
 */
public class StarshipFuelCellItem extends Item {
	public static final int FUEL_VALUE = 1000;

	private final int fuelValue;
	private final String tooltipKey;
	private final ChatFormatting accentColor;

	public StarshipFuelCellItem(Properties properties) {
		this(properties, FUEL_VALUE, "tooltip.galacticpurpose.starship_fuel_cell", ChatFormatting.GOLD);
	}

	public StarshipFuelCellItem(Properties properties, int fuelValue, String tooltipKey, ChatFormatting accentColor) {
		super(properties);
		this.fuelValue = fuelValue;
		this.tooltipKey = tooltipKey;
		this.accentColor = accentColor;
	}

	public int fuelValue() {
		return this.fuelValue;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable(this.tooltipKey, this.fuelValue).withStyle(this.accentColor));
	}
}
