package com.galacticpurpose.client.screen;

import com.galacticpurpose.block.TerraformingMachineBlockEntity.MachineStatus;
import com.galacticpurpose.menu.TerraformingMachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Telemetry-driven UI for Mars terraforming machines.
 */
public class TerraformingMachineScreen extends AbstractContainerScreen<TerraformingMachineMenu> {
	public TerraformingMachineScreen(TerraformingMachineMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		this.imageWidth = 176;
		this.imageHeight = 186;
		this.titleLabelX = 8;
		this.titleLabelY = 6;
		this.inventoryLabelX = 8;
		this.inventoryLabelY = 93;
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
		int x = this.leftPos;
		int y = this.topPos;

		// Outer panel
		graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF1A202C);
		graphics.renderOutline(x, y, this.imageWidth, this.imageHeight, 0xFF4A5568);
		graphics.fill(x + 4, y + 18, x + this.imageWidth - 4, y + 89, 0xFF11161F);

		// Slot 0: Battery (12, 26) & Slot 1: 3x Catalyst (12, 62)
		drawSlotBox(graphics, x + 11, y + 25);
		graphics.renderOutline(x + 11, y + 25, 18, 18, 0xFF00D4FF);
		drawSlotBox(graphics, x + 11, y + 61);
		graphics.renderOutline(x + 11, y + 61, 18, 18, this.menu.isCatalystBoosted() ? 0xFF4ADE80 : 0xFFF59E0B);

		// Energy bar (x + 34, y + 23, width 10, height 60)
		int barX = x + 34;
		int barY = y + 23;
		int barW = 10;
		int barH = 60;
		graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF0A0D12);
		graphics.renderOutline(barX, barY, barW, barH, 0xFF334155);

		float energyRatio = Math.min(1.0f, Math.max(0.0f,
			this.menu.energyStored() / (float) this.menu.energyCapacity()));
		int filledH = Math.round((barH - 2) * energyRatio);
		if (filledH > 0) {
			graphics.fill(barX + 1, barY + barH - 1 - filledH, barX + barW - 1, barY + barH - 1, 0xFF00D4FF);
		}

		// Right-side Mars terraforming progress bars
		drawMetricBar(graphics, x + 52, y + 38, 114, 12, this.menu.heatPercent() / 100.0f, 0xFFFF6B35);
		drawMetricBar(graphics, x + 52, y + 54, 114, 12, this.menu.pressurePercent() / 100.0f, 0xFFA855F7);
		drawMetricBar(graphics, x + 52, y + 70, 114, 12, this.menu.oxygenPercent() / 100.0f, 0xFF22C55E);

		// Player inventory & hotbar slots
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlotBox(graphics, x + 7 + col * 18, y + 103 + row * 18);
			}
		}
		for (int col = 0; col < 9; col++) {
			drawSlotBox(graphics, x + 7 + col * 18, y + 161);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xF1F5F9, false);
		graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xCBD5E1, false);

		MachineStatus status = this.menu.status();
		Component statusComp;
		if (status == MachineStatus.MISSING_PREREQUISITE) {
			var mt = this.menu.machineType();
			statusComp = Component.translatable(
				"gui.galacticpurpose.status.missing_prereq_detail",
				Math.round(mt.minHeatPercent()),
				Math.round(mt.minPressurePercent())
			);
		} else if (status == MachineStatus.ACTIVE && this.menu.isCatalystBoosted()) {
			statusComp = Component.translatable("gui.galacticpurpose.status.active_boosted");
		} else {
			statusComp = Component.translatable(status.translationKey());
		}
		graphics.drawString(
			this.font,
			statusComp,
			52,
			24,
			status == MachineStatus.ACTIVE && this.menu.isCatalystBoosted() ? 0x4ADE80 : status.colorRgb(),
			false
		);

		graphics.drawString(
			this.font,
			Component.translatable("gui.galacticpurpose.heat_bar", String.format("%.1f", this.menu.heatPercent())),
			55,
			40,
			0xFFFFFF,
			true
		);
		graphics.drawString(
			this.font,
			Component.translatable("gui.galacticpurpose.pressure_bar", String.format("%.1f", this.menu.pressurePercent())),
			55,
			56,
			0xFFFFFF,
			true
		);
		graphics.drawString(
			this.font,
			Component.translatable("gui.galacticpurpose.oxygen_bar", String.format("%.1f", this.menu.oxygenPercent())),
			55,
			72,
			0xFFFFFF,
			true
		);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);

		int barX = this.leftPos + 34;
		int barY = this.topPos + 23;
		if (mouseX >= barX && mouseX <= barX + 10 && mouseY >= barY && mouseY <= barY + 60) {
			graphics.renderTooltip(
				this.font,
				Component.translatable(
					"gui.galacticpurpose.energy_tooltip",
					this.menu.energyStored(),
					this.menu.energyCapacity()
				),
				mouseX,
				mouseY
			);
		} else {
			this.renderTooltip(graphics, mouseX, mouseY);
		}
	}

	private static void drawSlotBox(GuiGraphics graphics, int x, int y) {
		graphics.fill(x, y, x + 18, y + 18, 0xFF2D3748);
		graphics.fill(x + 1, y + 1, x + 17, y + 17, 0xFF0F172A);
	}

	private static void drawMetricBar(
		GuiGraphics graphics,
		int x,
		int y,
		int width,
		int height,
		float ratio,
		int fillColor
	) {
		graphics.fill(x, y, x + width, y + height, 0xFF0A0D12);
		graphics.renderOutline(x, y, width, height, 0xFF334155);
		int filled = Math.round((width - 2) * Math.min(1.0f, Math.max(0.0f, ratio)));
		if (filled > 0) {
			graphics.fill(x + 1, y + 1, x + 1 + filled, y + height - 1, fillColor);
		}
	}
}
