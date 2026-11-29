package com.galacticpurpose.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Planetary forged combat weapons crafted from exoplanet mob drops (Ignis/Thermium, Abyssal Scale, Bio-Chitin).
 */
public class ExoWeaponItem extends SwordItem {
	public enum Kind {
		IGNIS_BLADE("tooltip.galacticpurpose.ignis_thermal_blade", ChatFormatting.GOLD),
		ABYSSAL_HARPOON("tooltip.galacticpurpose.abyssal_harpoon", ChatFormatting.AQUA);

		private final String tooltipKey;
		private final ChatFormatting color;

		Kind(String tooltipKey, ChatFormatting color) {
			this.tooltipKey = tooltipKey;
			this.color = color;
		}
	}

	private final Kind kind;

	public ExoWeaponItem(Tier tier, Kind kind, Properties properties) {
		super(tier, properties);
		this.kind = kind;
	}

	@Override
	public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		boolean res = super.hurtEnemy(stack, target, attacker);
		if (res) {
			if (this.kind == Kind.IGNIS_BLADE) {
				target.igniteForSeconds(5.0f);
			} else if (this.kind == Kind.ABYSSAL_HARPOON) {
				if (target.isInWaterRainOrBubble() || attacker.isInWater()) {
					target.hurt(attacker.damageSources().magic(), 4.5f);
					attacker.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, true));
				}
				target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
			}
		}
		return res;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable(this.kind.tooltipKey).withStyle(this.kind.color));
	}
}
