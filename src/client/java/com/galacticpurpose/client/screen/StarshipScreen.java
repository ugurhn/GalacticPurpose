package com.galacticpurpose.client.screen;

import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.menu.StarshipMenu;
import com.galacticpurpose.wormhole.WormholeLinkCalculator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/**
 * Clean, spacious Horizon Lander Console Screen clearly separating Thruster Fuel (Fuel Cells)
 * from Ship RF Power (Energy Cells for cabin/suit charging), with readable action buttons and tooltips.
 */
public class StarshipScreen extends AbstractContainerScreen<StarshipMenu> {
	public StarshipScreen(StarshipMenu menu, Inventory inv, Component title) {
		super(menu, inv, title);
		this.imageWidth = 220;
		this.imageHeight = 228;
		this.titleLabelX = 10;
		this.titleLabelY = 6;
		this.inventoryLabelX = 29;
		this.inventoryLabelY = 136;
	}

	@Override
	protected void init() {
		super.init();
		int bx1 = this.leftPos + 10;
		int bx2 = this.leftPos + 112;
		int row1 = this.topPos + 46;
		int row2 = this.topPos + 63;

		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.galacticpurpose.ship_btn_launch_short"),
			b -> pressButton(0)
		).bounds(bx1, row1, 98, 15).build());
		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.galacticpurpose.ship_btn_pack"),
			b -> pressButton(1)
		).bounds(bx2, row1, 98, 15).build());
		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.galacticpurpose.ship_btn_void_short"),
			b -> pressButton(2)
		).bounds(bx1, row2, 98, 15).build());
		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.galacticpurpose.ship_btn_earth_short"),
			b -> pressButton(3)
		).bounds(bx2, row2, 98, 15).build());
	}

	private void pressButton(int id) {
		if (this.minecraft != null && this.minecraft.gameMode != null) {
			this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
			this.onClose();
		}
	}

	@Override
	protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
		int x = this.leftPos;
		int y = this.topPos;
		g.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF0C1322);
		g.renderOutline(x, y, this.imageWidth, this.imageHeight, 0xFF38BDF8);
		g.fill(x + 1, y + 1, x + this.imageWidth - 1, y + 17, 0xFF132038);

		// Left Fuel Panel (Orange)
		g.fill(x + 7, y + 20, x + 108, y + 44, 0xFF141B2B);
		g.renderOutline(x + 7, y + 20, 101, 24, 0x88F97316);
		drawSlot(g, x + 9, y + 23, 0xFFF97316);
		float fuelRatio = Mth.clamp(this.menu.fuelUnits() / (float) InterstellarShipEntity.MAX_FUEL, 0.0f, 1.0f);
		drawBar(g, x + 31, y + 34, 73, 7, fuelRatio, 0xFFF97316);

		// Right RF Power Panel (Cyan)
		g.fill(x + 111, y + 20, x + 213, y + 44, 0xFF141B2B);
		g.renderOutline(x + 111, y + 20, 102, 24, 0x8800D4FF);
		drawSlot(g, x + 113, y + 23, 0xFF00D4FF);
		float rfRatio = Mth.clamp((this.menu.energyKilo() * 1000.0f) / (float) InterstellarShipEntity.MAX_ENERGY, 0.0f, 1.0f);
		drawBar(g, x + 135, y + 34, 74, 7, rfRatio, 0xFF00D4FF);

		// 27 Cargo slots (centered x=28, y=81)
		for (int r = 0; r < 3; r++) {
			for (int c = 0; c < 9; c++) {
				drawSlot(g, x + 28 + c * 18, y + 81 + r * 18, 0xFF334155);
			}
		}
		// Player inventory & hotbar
		for (int r = 0; r < 3; r++) {
			for (int c = 0; c < 9; c++) {
				drawSlot(g, x + 28 + c * 18, y + 145 + r * 18, 0xFF1E293B);
			}
		}
		for (int c = 0; c < 9; c++) {
			drawSlot(g, x + 28 + c * 18, y + 203, 0xFF1E293B);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFFACC15, false);
		g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF94A3B8, false);

		String fuelLbl = Component.translatable("gui.galacticpurpose.ship_fuel_lbl", this.menu.fuelUnits()).getString();
		g.drawString(this.font, fuelLbl, 31, 23, 0xFFFDBA74, false);

		String rfLbl = Component.translatable("gui.galacticpurpose.ship_rf_lbl", this.menu.energyKilo()).getString();
		g.drawString(this.font, rfLbl, 135, 23, 0xFF7DD3FC, false);

		WormholeLinkCalculator.LinkStatus[] vals = WormholeLinkCalculator.LinkStatus.values();
		int ord = this.menu.linkStatusOrdinal();
		WormholeLinkCalculator.LinkStatus st = (ord >= 0 && ord < vals.length) ? vals[ord] : WormholeLinkCalculator.LinkStatus.UNLINKED;
		int col = st == WormholeLinkCalculator.LinkStatus.OPEN ? 0xFF22C55E
			: (st == WormholeLinkCalculator.LinkStatus.UNLINKED ? 0xFF94A3B8 : 0xFFEF4444);
		String linkTxt = st.name();
		g.drawString(this.font, linkTxt, this.imageWidth - this.font.width(linkTxt) - 10, 6, col, false);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		int x = this.leftPos;
		int y = this.topPos;
		if (mouseX >= x + 7 && mouseX <= x + 108 && mouseY >= y + 20 && mouseY <= y + 44
			&& this.hoveredSlot == null) {
			g.renderComponentTooltip(this.font, List.of(
				Component.translatable("gui.galacticpurpose.ship_fuel_tip_1", this.menu.fuelUnits(), InterstellarShipEntity.MAX_FUEL),
				Component.translatable("gui.galacticpurpose.ship_fuel_tip_2")
			), mouseX, mouseY);
		} else if (mouseX >= x + 111 && mouseX <= x + 213 && mouseY >= y + 20 && mouseY <= y + 44
			&& this.hoveredSlot == null) {
			g.renderComponentTooltip(this.font, List.of(
				Component.translatable("gui.galacticpurpose.ship_rf_tip_1", this.menu.energyKilo(), InterstellarShipEntity.MAX_ENERGY / 1000L),
				Component.translatable("gui.galacticpurpose.ship_rf_tip_2")
			), mouseX, mouseY);
		} else {
			this.renderTooltip(g, mouseX, mouseY);
		}
	}

	private static void drawSlot(GuiGraphics g, int x, int y, int border) {
		g.fill(x, y, x + 18, y + 18, 0xFF162033);
		g.renderOutline(x, y, 18, 18, border);
	}

	private static void drawBar(GuiGraphics g, int x, int y, int w, int h, float ratio, int color) {
		g.fill(x, y, x + w, y + h, 0xFF090E18);
		g.renderOutline(x, y, w, h, 0xFF334155);
		int fill = Math.round((w - 2) * ratio);
		if (fill > 0) {
			g.fill(x + 1, y + 1, x + 1 + fill, y + h - 1, color);
		}
	}
}
