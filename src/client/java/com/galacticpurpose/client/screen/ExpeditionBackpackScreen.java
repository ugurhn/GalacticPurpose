package com.galacticpurpose.client.screen;

import com.galacticpurpose.menu.ExpeditionBackpackMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Sleek sci-fi Astronaut Expedition Backpack screen adapting cleanly to 27 / 45 / 54 slot tiers.
 */
public class ExpeditionBackpackScreen extends AbstractContainerScreen<ExpeditionBackpackMenu> {

	public ExpeditionBackpackScreen(ExpeditionBackpackMenu menu, Inventory inv, Component title) {
		super(menu, inv, title);
		this.imageWidth = 176;
		this.imageHeight = 114 + menu.rows() * 18;
		this.titleLabelX = 8;
		this.titleLabelY = 6;
		this.inventoryLabelX = 8;
		this.inventoryLabelY = 21 + menu.rows() * 18;
	}

	@Override
	protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
		int x = this.leftPos;
		int y = this.topPos;
		int borderCol = switch (this.menu.tier()) {
			case 3 -> 0xFFA855F7;
			case 2 -> 0xFFF59E0B;
			default -> 0xFF38BDF8;
		};

		g.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF0A101D);
		g.renderOutline(x, y, this.imageWidth, this.imageHeight, borderCol);
		g.fill(x + 1, y + 1, x + this.imageWidth - 1, y + 15, 0xFF101C30);

		// Backpack grid slots
		for (int row = 0; row < this.menu.rows(); row++) {
			for (int col = 0; col < 9; col++) {
				drawSlot(g, x + 7 + col * 18, y + 17 + row * 18, 0xFF152238, 0xFF2B4162);
			}
		}

		// Player inventory & hotbar
		int invTop = y + 31 + this.menu.rows() * 18;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				int invIdx = col + row * 9 + 9;
				boolean locked = invIdx == this.menu.lockedInvSlot();
				drawSlot(g, x + 7 + col * 18, invTop + row * 18, locked ? 0xFF28191D : 0xFF131B2A, locked ? borderCol : 0xFF243248);
			}
		}
		int hotbarTop = invTop + 58;
		for (int col = 0; col < 9; col++) {
			boolean locked = col == this.menu.lockedInvSlot();
			drawSlot(g, x + 7 + col * 18, hotbarTop, locked ? 0xFF28191D : 0xFF131B2A, locked ? borderCol : 0xFF243248);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		int titleCol = switch (this.menu.tier()) {
			case 3 -> 0xFFD8B4FE;
			case 2 -> 0xFFFDE047;
			default -> 0xFF7DD3FC;
		};
		g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, titleCol, false);
		String capText = this.menu.usedSlots() + "/" + (this.menu.rows() * 9);
		g.drawString(this.font, capText, this.imageWidth - this.font.width(capText) - 8, 6, 0xFF94A3B8, false);
		g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF94A3B8, false);
		if (this.menu.feedsSuitEnergy()) {
			Component rfTag = Component.translatable("gui.galacticpurpose.backpack_rf_active");
			g.drawString(this.font, rfTag, this.imageWidth - this.font.width(rfTag) - 8, this.inventoryLabelY, 0xFF4ADE80, false);
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		this.renderTooltip(g, mouseX, mouseY);
	}

	private static void drawSlot(GuiGraphics g, int x, int y, int bg, int outline) {
		g.fill(x, y, x + 18, y + 18, bg);
		g.renderOutline(x, y, 18, 18, outline);
	}
}
