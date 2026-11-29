package com.galacticpurpose.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Sci-fi Black-Box Archive Tablet screen displaying multi-paragraph Expedition Chronicles
 * with crew metadata, transmission status, and narrative guidance.
 */
public class ExpeditionLogScreen extends Screen {
	private final int logNumber;
	private int leftPos;
	private int topPos;
	private int panelW;
	private int panelH;

	public ExpeditionLogScreen(int logNumber) {
		super(Component.translatable("lore.galacticpurpose.log" + logNumber + ".title"));
		this.logNumber = logNumber;
	}

	public static void open(int logNumber) {
		Minecraft.getInstance().setScreen(new ExpeditionLogScreen(logNumber));
	}

	@Override
	protected void init() {
		this.panelW = Math.min(340, this.width - 20);
		this.panelH = Math.min(224, this.height - 20);
		this.leftPos = (this.width - this.panelW) / 2;
		this.topPos = (this.height - this.panelH) / 2;

		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.done"),
			btn -> this.onClose()
		).bounds(this.leftPos + (this.panelW - 92) / 2, this.topPos + this.panelH - 25, 92, 18).build());
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.renderBackground(g, mouseX, mouseY, partialTick);
		int accent = switch (this.logNumber) {
			case 1 -> 0xFFF97316;
			case 2 -> 0xFF0EA5E9;
			case 3 -> 0xFFA855F7;
			case 4 -> 0xFF22C55E;
			case 5 -> 0xFFFACC15;
			default -> 0xFF38BDF8;
		};

		// Beveled dark titanium black-box chassis
		g.fill(this.leftPos, this.topPos, this.leftPos + this.panelW, this.topPos + this.panelH, 0xF0070D17);
		g.renderOutline(this.leftPos, this.topPos, this.panelW, this.panelH, accent);
		g.fill(this.leftPos + 1, this.topPos + 1, this.leftPos + this.panelW - 1, this.topPos + 24, 0xFF101C30);
		g.fill(this.leftPos + 1, this.topPos + 24, this.leftPos + this.panelW - 1, this.topPos + 25, accent);
		// Corner tactical brackets
		g.fill(this.leftPos + 3, this.topPos + 3, this.leftPos + 10, this.topPos + 5, accent);
		g.fill(this.leftPos + this.panelW - 10, this.topPos + 3, this.leftPos + this.panelW - 3, this.topPos + 5, accent);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		String base = "lore.galacticpurpose.log" + this.logNumber;
		int cx = this.leftPos + 14;
		int cw = this.panelW - 28;

		g.drawString(this.font, Component.translatable(base + ".title"), cx, this.topPos + 8, 0xFFFACC15, true);

		// Metadata banner (author + timestamp)
		int y = this.topPos + 31;
		g.fill(cx - 2, y - 2, cx + cw + 2, y + 14, 0x8816253E);
		g.drawString(this.font, Component.translatable(base + ".meta"), cx + 3, y + 2, 0xFF7DD3FC, false);
		y += 22;

		// Multi-paragraph black-box transcript
		y = drawParagraph(g, cx, y, cw, base + ".line1", 0xFFE2E8F0) + 7;
		y = drawParagraph(g, cx, y, cw, base + ".line2", 0xFFCBD5E1) + 7;
		y = drawParagraph(g, cx, y, cw, base + ".line3", 0xFF93C5FD) + 8;

		// Highlighted mission takeaway / directive footer
		if (y < this.topPos + this.panelH - 36) {
			g.fill(cx - 2, y - 3, cx + cw + 2, Math.min(this.topPos + this.panelH - 30, y + 24), 0x881B2C45);
			drawParagraph(g, cx + 3, y, cw - 6, base + ".directive", 0xFFFDE047);
		}
	}

	private int drawParagraph(GuiGraphics g, int x, int y, int width, String key, int color) {
		List<FormattedCharSequence> lines = this.font.split(Component.translatable(key), width);
		int curY = y;
		for (FormattedCharSequence line : lines) {
			if (curY > this.topPos + this.panelH - 36) {
				break;
			}
			g.drawString(this.font, line, x, curY, color, false);
			curY += 10;
		}
		return curY;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
