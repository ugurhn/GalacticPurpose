package com.galacticpurpose.client.screen;

import com.galacticpurpose.menu.DeepSpaceTelescopeMenu;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * Interactive Deep Space Telescope Star Chart & Spectrometer Screen with pixel-aligned slots,
 * crisp ghost-item guides (RF Battery, Optics Booster, Coordinate Card), clear tooltips, and
 * non-clipping full-name planet tabs.
 */
public class DeepSpaceTelescopeScreen extends AbstractContainerScreen<DeepSpaceTelescopeMenu> {
	private final Button[] targetButtons = new Button[3];
	private Button scanButton;

	public DeepSpaceTelescopeScreen(DeepSpaceTelescopeMenu menu, Inventory inv, Component title) {
		super(menu, inv, title);
		this.imageWidth = 196;
		this.imageHeight = 198;
		this.titleLabelX = 8;
		this.titleLabelY = 6;
		this.inventoryLabelX = 16;
		this.inventoryLabelY = 102;
	}

	@Override
	protected void init() {
		super.init();
		String[] labels = {"Hephaestus-IV", "Pelagia-9", "Nyx-0"};
		int[] bx = {this.leftPos + 8, this.leftPos + 84, this.leftPos + 144};
		int[] bw = {74, 58, 44};
		for (int i = 0; i < 3; i++) {
			final int idx = i;
			this.targetButtons[i] = this.addRenderableWidget(
				Button.builder(Component.literal(labels[i]), b -> press(idx))
					.bounds(bx[i], this.topPos + 18, bw[i], 14)
					.build()
			);
		}
		this.scanButton = this.addRenderableWidget(
			Button.builder(Component.translatable("gui.galacticpurpose.telescope_scan_btn"), b -> press(3))
				.bounds(this.leftPos + 58, this.topPos + 67, 102, 18)
				.build()
		);
	}

	private void press(int id) {
		if (this.minecraft != null && this.minecraft.gameMode != null) {
			this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
		}
	}

	@Override
	protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
		int x = this.leftPos;
		int y = this.topPos;
		g.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF0A0F1D);
		g.renderOutline(x, y, this.imageWidth, this.imageHeight, 0xFF38BDF8);

		// Selected target indicator border
		int sel = this.menu.selectedTargetIndex();
		if (sel >= 0 && sel < 3 && this.targetButtons[sel] != null) {
			Button b = this.targetButtons[sel];
			g.renderOutline(b.getX() - 1, b.getY() - 1, b.getWidth() + 2, b.getHeight() + 2, 0xFFFACC15);
		}

		// Starfield spectrometer viewport
		g.fill(x + 8, y + 36, x + 188, y + 61, 0xFF060B14);
		g.renderOutline(x + 8, y + 36, 180, 25, 0xFF1E3A5F);

		// Pixel-aligned slots matching DeepSpaceTelescopeMenu (12,68), (34,68), (168,68) with faint ghost icons!
		drawGuidedSlot(g, x + 11, y + 67, 0xFF38BDF8, 0, new ItemStack(ModItems.LEAD_ENERGY_CELL));
		drawGuidedSlot(g, x + 33, y + 67, 0xFFA855F7, 1, new ItemStack(Items.AMETHYST_SHARD));
		drawGuidedSlot(g, x + 167, y + 67, 0xFFFACC15, 2, new ItemStack(ModItems.forCoordinateCard(ExoplanetRoute.HEPHAESTUS_IV)));

		// Energy progress bar along bottom of telemetry area
		g.fill(x + 8, y + 90, x + 188, y + 96, 0xFF111827);
		float eRatio = Math.min(1.0f, this.menu.energyStored() / (float) Math.max(1L, this.menu.energyCapacity()));
		int eW = Math.round(178 * eRatio);
		if (eW > 0) {
			g.fill(x + 9, y + 91, x + 9 + eW, y + 95, 0xFF38BDF8);
		}
		if (this.menu.isScanning()) {
			int sW = Math.round(178 * Math.min(1.0f, this.menu.scanTicks() / 80.0f));
			g.fill(x + 9, y + 57, x + 9 + sW, y + 60, 0xFF4ADE80);
		}

		// Player inventory & hotbar slots matching DeepSpaceTelescopeMenu (16 + col*18, 114 + row*18 / 172)
		for (int r = 0; r < 3; r++) {
			for (int c = 0; c < 9; c++) {
				drawPlainSlot(g, x + 15 + c * 18, y + 113 + r * 18);
			}
		}
		for (int c = 0; c < 9; c++) {
			drawPlainSlot(g, x + 15 + c * 18, y + 171);
		}
	}

	private void drawGuidedSlot(GuiGraphics g, int sx, int sy, int border, int slotIdx, ItemStack ghost) {
		g.fill(sx, sy, sx + 18, sy + 18, 0xFF151E30);
		g.renderOutline(sx, sy, 18, 18, border);
		if (this.menu.getSlot(slotIdx).getItem().isEmpty()) {
			g.renderFakeItem(ghost, sx + 1, sy + 1);
			g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xA8101828);
		}
	}

	private static void drawPlainSlot(GuiGraphics g, int x, int y) {
		g.fill(x, y, x + 18, y + 18, 0xFF151E30);
		g.renderOutline(x, y, 18, 18, 0xFF283750);
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFF38BDF8, false);
		g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF94A3B8, false);

		ExoplanetRoute target = switch (this.menu.selectedTargetIndex()) {
			case 1 -> ExoplanetRoute.PELAGIA_9;
			case 2 -> ExoplanetRoute.NYX_0;
			default -> ExoplanetRoute.HEPHAESTUS_IV;
		};
		g.drawString(this.font, Component.translatable(target.translationKey()), 12, 39, target.accentRgb(), false);

		String statusKey = switch (this.menu.statusCode()) {
			case 1 -> "gui.galacticpurpose.telescope_st_mars";
			case 2 -> "gui.galacticpurpose.telescope_st_sky";
			case 3 -> "gui.galacticpurpose.telescope_st_scanning";
			case 4 -> "gui.galacticpurpose.telescope_st_ready_card";
			case 5 -> "gui.galacticpurpose.telescope_st_low_rf";
			default -> "gui.galacticpurpose.telescope_st_idle";
		};
		int statusCol = this.menu.statusCode() == 4 ? 0xFF4ADE80 : (this.menu.statusCode() == 3 ? 0xFFFACC15 : 0xFFCBD5E1);
		g.drawString(this.font, Component.translatable(statusKey), 12, 49, statusCol, false);
		if (this.scanButton != null) {
			this.scanButton.active = !this.menu.isScanning() && this.menu.statusCode() == 0;
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		int x = this.leftPos;
		int y = this.topPos;
		if (inBox(mouseX, mouseY, x + 11, y + 67, 18, 18) && this.menu.getSlot(0).getItem().isEmpty()) {
			g.renderComponentTooltip(this.font, List.of(
				Component.translatable("gui.galacticpurpose.telescope_slot_battery_title").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
				Component.translatable("gui.galacticpurpose.telescope_slot_battery_desc").withStyle(ChatFormatting.GRAY)
			), mouseX, mouseY);
			return;
		}
		if (inBox(mouseX, mouseY, x + 33, y + 67, 18, 18) && this.menu.getSlot(1).getItem().isEmpty()) {
			g.renderComponentTooltip(this.font, List.of(
				Component.translatable("gui.galacticpurpose.telescope_slot_optics_title").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
				Component.translatable("gui.galacticpurpose.telescope_slot_optics_desc").withStyle(ChatFormatting.GRAY)
			), mouseX, mouseY);
			return;
		}
		if (inBox(mouseX, mouseY, x + 167, y + 67, 18, 18) && this.menu.getSlot(2).getItem().isEmpty()) {
			g.renderComponentTooltip(this.font, List.of(
				Component.translatable("gui.galacticpurpose.telescope_slot_card_title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				Component.translatable("gui.galacticpurpose.telescope_slot_card_desc").withStyle(ChatFormatting.GRAY)
			), mouseX, mouseY);
			return;
		}
		this.renderTooltip(g, mouseX, mouseY);
	}

	private static boolean inBox(int mx, int my, int x, int y, int w, int h) {
		return mx >= x && mx <= x + w && my >= y && my <= y + h;
	}
}
