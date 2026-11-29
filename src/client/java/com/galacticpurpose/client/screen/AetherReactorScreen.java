package com.galacticpurpose.client.screen;

import com.galacticpurpose.menu.AetherReactorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * UI screen for the 5x5x5 Sanctuary Aether Reactor.
 */
public class AetherReactorScreen extends AbstractContainerScreen<AetherReactorMenu> {
	public AetherReactorScreen(AetherReactorMenu menu, Inventory inventory, Component title) {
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

		graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF151C28);
		graphics.renderOutline(x, y, this.imageWidth, this.imageHeight, 0xFF38BDF8);
		graphics.fill(x + 4, y + 18, x + this.imageWidth - 4, y + 89, 0xFF0E141D);

		// Energy Bar (x+16, y+24, 14x60)
		int barX = x + 16;
		int barY = y + 24;
		int barW = 14;
		int barH = 60;
		graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF070A0F);
		graphics.renderOutline(barX, barY, barW, barH, 0xFF334155);
		float ratio = Math.min(1.0f, Math.max(0.0f, this.menu.energyStored() / (float) this.menu.energyCapacity()));
		int filled = Math.round((barH - 2) * ratio);
		if (filled > 0) {
			graphics.fill(barX + 1, barY + barH - 1 - filled, barX + barW - 1, barY + barH - 1, 0xFF00E5FF);
		}

		// Slots: Fuel (0: 56,36), Coolant (1: 56,62), Charge target (2: 134,48)
		drawSlotBox(graphics, x + 55, y + 35, 0xFFFACC15);
		drawSlotBox(graphics, x + 55, y + 61, 0xFF38BDF8);
		drawSlotBox(graphics, x + 133, y + 47, 0xFF22C55E);

		// Reaction burn progress
		float burnRatio = Math.min(1.0f, Math.max(0.0f, this.menu.burnRemaining() / (float) this.menu.burnTotal()));
		graphics.fill(x + 80, y + 51, x + 124, y + 61, 0xFF070A0F);
		graphics.renderOutline(x + 80, y + 51, 44, 10, 0xFF334155);
		int bFill = Math.round(42 * burnRatio);
		if (bFill > 0) {
			graphics.fill(x + 81, y + 52, x + 81 + bFill, y + 60, 0xFF38BDF8);
		}

		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlotBox(graphics, x + 7 + col * 18, y + 103 + row * 18, 0xFF2D3748);
			}
		}
		for (int col = 0; col < 9; col++) {
			drawSlotBox(graphics, x + 7 + col * 18, y + 161, 0xFF2D3748);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFFACC15, false);
		graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xCBD5E1, false);

		String structKey = this.menu.isMultiblockValid()
			? "gui.galacticpurpose.wormhole_struct_ok"
			: "gui.galacticpurpose.wormhole_struct_bad";
		graphics.drawString(
			this.font,
			Component.translatable(structKey),
			130, 6,
			this.menu.isMultiblockValid() ? 0xFF22C55E : 0xFFEF4444,
			false
		);

		graphics.drawString(
			this.font,
			Component.translatable("gui.galacticpurpose.reactor_output", String.format("%,d", this.menu.outputPerTick())),
			40, 22,
			this.menu.outputPerTick() > 0 ? 0xFF38BDF8 : 0xFF94A3B8,
			false
		);
		graphics.pose().pushPose();
		graphics.pose().translate(40.0f, 79.0f, 0.0f);
		graphics.pose().scale(0.84f, 0.84f, 1.0f);
		graphics.drawString(
			this.font,
			String.format("%,d / %,d RF", this.menu.energyStored(), this.menu.energyCapacity()),
			0, 0,
			0xFF7DD3FC,
			false
		);
		graphics.pose().popPose();
		graphics.drawString(
			this.font,
			Component.translatable("gui.galacticpurpose.reactor_coolant", this.menu.coolantRemaining() / 20),
			80, 66,
			this.menu.coolantRemaining() > 0 ? 0xFF7DD3FC : 0xFFF59E0B,
			false
		);
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		int barX = this.leftPos + 16;
		int barY = this.topPos + 24;
		if (mouseX >= barX && mouseX <= barX + 14 && mouseY >= barY && mouseY <= barY + 60) {
			graphics.renderTooltip(
				this.font,
				Component.translatable(
					"gui.galacticpurpose.energy_tooltip",
					String.format("%,d", this.menu.energyStored()),
					String.format("%,d", this.menu.energyCapacity())
				),
				mouseX,
				mouseY
			);
		} else {
			this.renderTooltip(graphics, mouseX, mouseY);
		}
	}

	private static void drawSlotBox(GuiGraphics graphics, int x, int y, int borderColor) {
		graphics.fill(x, y, x + 18, y + 18, borderColor);
		graphics.fill(x + 1, y + 1, x + 17, y + 17, 0xFF0F172A);
	}
}
