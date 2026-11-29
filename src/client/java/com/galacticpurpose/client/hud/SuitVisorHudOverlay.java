package com.galacticpurpose.client.hud;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.registry.ModItems;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Subtle unobstructed 1st-person helmet visor corner HUD frame when wearing Lead, Thermal,
 * or Deep-Pressure exo-suit helmets, giving immersive aerospace feedback without blocking sightlines.
 */
public final class SuitVisorHudOverlay {
	private static final ResourceLocation VISOR_TEX = GalacticPurpose.id("textures/misc/suit_visor.png");

	private SuitVisorHudOverlay() {
	}

	public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options.hideGui || mc.player == null || !mc.options.getCameraType().isFirstPerson()) {
			return;
		}
		ItemStack head = mc.player.getItemBySlot(EquipmentSlot.HEAD);
		if (head.isEmpty()) {
			return;
		}
		float r, g, b;
		if (head.is(ModItems.LEAD_HELMET)) {
			r = 1.0f; g = 0.88f; b = 0.56f;
		} else if (head.is(ModItems.THERMAL_HELMET)) {
			r = 1.0f; g = 0.72f; b = 0.52f;
		} else if (head.is(ModItems.PRESSURE_HELMET)) {
			r = 0.68f; g = 0.94f; b = 1.0f;
		} else {
			return;
		}
		int w = graphics.guiWidth();
		int h = graphics.guiHeight();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShaderColor(r, g, b, 0.52f);
		graphics.blit(VISOR_TEX, 0, 0, 0.0f, 0.0f, w, h, w, h);
		RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
		RenderSystem.disableBlend();
	}
}
