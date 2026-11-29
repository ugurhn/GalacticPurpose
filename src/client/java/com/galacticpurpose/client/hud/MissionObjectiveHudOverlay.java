package com.galacticpurpose.client.hud;

import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.progression.MissionProgress;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Renders a compact, toggleable ([H]) live Mission Objective tracker so new players always know
 * which Act they are in and what concrete next step to take.
 */
public final class MissionObjectiveHudOverlay {
	private static KeyMapping keyToggleObjectiveHud;

	private MissionObjectiveHudOverlay() {
	}

	public static void registerKeyBindings() {
		keyToggleObjectiveHud = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.galacticpurpose.toggle_objective_hud",
			InputConstants.Type.KEYSYM,
			GLFW.GLFW_KEY_H,
			"key.categories.galacticpurpose"
		));
	}

	public static void tickInput(Minecraft mc) {
		if (keyToggleObjectiveHud == null) {
			return;
		}
		if (mc.player == null || mc.screen != null) {
			while (keyToggleObjectiveHud.consumeClick()) {}
			return;
		}
		while (keyToggleObjectiveHud.consumeClick()) {
			boolean nowVisible = ClientProgressionState.toggleObjectiveHudVisible();
			mc.player.displayClientMessage(
				Component.translatable(nowVisible
					? "message.galacticpurpose.objective_hud_shown"
					: "message.galacticpurpose.objective_hud_hidden"
				).withStyle(ChatFormatting.AQUA),
				true
			);
		}
	}

	public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.options.hideGui
			|| mc.player == null
			|| !ClientProgressionState.isObjectiveHudVisible()
			|| ClientOrbitalTransitState.inTransit()
			|| mc.player.getVehicle() instanceof InterstellarShipEntity) {
			return;
		}

		MissionProgress.Objective obj = ClientProgressionState.resolveLiveObjective();
		Component header = Component.translatable("hud.galacticpurpose.objective_act_header", obj.actNumber());
		Component toggleHint = Component.literal("[H]");
		Component body = ClientProgressionState.formatObjectiveComponent(obj);

		Font font = mc.font;
		int maxCardW = Math.min(234, Math.max(152, graphics.guiWidth() / 2 - 16));
		int innerW = maxCardW - 14;
		List<FormattedCharSequence> lines = font.split(body, innerW);
		int shownLines = Math.min(lines.size(), 3);

		int headerW = font.width(header) + font.width(toggleHint) + 12;
		int bodyW = 0;
		for (int i = 0; i < shownLines; i++) {
			bodyW = Math.max(bodyW, font.width(lines.get(i)));
		}
		int width = Math.min(maxCardW, Math.max(headerW, bodyW) + 14);
		int height = 16 + shownLines * 10 + 4;

		int x = 8;
		int y;
		boolean onExo = ClientExoplanetState.isActiveInDimension()
			|| (mc.level != null && com.galacticpurpose.wormhole.ExoplanetRoute.fromDimensionId(mc.level.dimension().location()) != null);
		if (onExo) {
			y = ExoplanetHudOverlay.lastRenderedBottomY() + 4;
		} else if (ClientClimateState.isActiveInDimension()) {
			y = 38;
		} else {
			// On Mars, MarsHudOverlay is top-right, so top-left is completely free!
			y = 8;
		}

		int accent = obj.actNumber() >= 6 ? 0xFF22C55E : 0xFFFACC15;
		graphics.fill(x, y, x + width, y + height, 0xB4090F1A);
		graphics.renderOutline(x, y, width, height, 0xCC243B5C);
		graphics.fill(x, y, x + 2, y + height, accent);

		graphics.drawString(font, header, x + 6, y + 4, accent & 0xFFFFFF, true);
		graphics.drawString(font, toggleHint, x + width - font.width(toggleHint) - 5, y + 4, 0x64748B, false);

		int ly = y + 15;
		for (int i = 0; i < shownLines; i++) {
			graphics.drawString(font, lines.get(i), x + 6, ly, 0xF1F5F9, true);
			ly += 10;
		}
	}
}
