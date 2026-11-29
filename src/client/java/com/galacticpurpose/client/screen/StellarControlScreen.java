package com.galacticpurpose.client.screen;

import com.galacticpurpose.menu.StellarControlMenu;
import com.galacticpurpose.stellar.StellarEngineeringCalculator;
import com.galacticpurpose.stellar.StellarStage;
import com.galacticpurpose.stellar.StellarVantageMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Guided step-by-step Stellar Control Console UI: highlights exactly what the pilot must do next
 * across Stage 1 (Void Extraction) and Stage 2 (Earth Orbit Star Spawner).
 */
public class StellarControlScreen extends AbstractContainerScreen<StellarControlMenu> {
	private Button btnVoid;
	private Button btnEarthOrbit;
	private Button btnLandOrReturn;
	private Button btnBackOrigin;
	private Button btnLockSun;
	private Button btnDestabilize;
	private Button btnSpectrum;
	private Button btnIgnite;

	public StellarControlScreen(StellarControlMenu menu, Inventory inv, Component title) {
		super(menu, inventoryOrFallback(inv), title);
		this.imageWidth = 252;
		this.imageHeight = 224;
		this.titleLabelX = 8;
		this.titleLabelY = 6;
		this.inventoryLabelX = 46;
		this.inventoryLabelY = 131;
	}

	private static Inventory inventoryOrFallback(Inventory inv) {
		return inv;
	}

	@Override
	protected void init() {
		super.init();
		int x = this.leftPos;
		int y = this.topPos;

		// Row 1 (y+68): Sector Navigation
		this.btnVoid = this.addRenderableWidget(Button.builder(
			Component.translatable("gui.galacticpurpose.stellar_btn_void"),
			b -> pressButton(StellarControlMenu.BTN_GOTO_DEEP_VOID, false)
		).bounds(x + 34, y + 68, 66, 16)
			.tooltip(Tooltip.create(Component.translatable("gui.galacticpurpose.stellar_tip_void")))
			.build());

		this.btnEarthOrbit = this.addRenderableWidget(Button.builder(
			Component.translatable("gui.galacticpurpose.stellar_btn_earth_orbit"),
			b -> pressButton(StellarControlMenu.BTN_GOTO_EARTH_ORBIT, false)
		).bounds(x + 103, y + 68, 72, 16)
			.tooltip(Tooltip.create(Component.translatable("gui.galacticpurpose.stellar_tip_earth")))
			.build());

		this.btnLandOrReturn = this.addRenderableWidget(Button.builder(
			Component.translatable("gui.galacticpurpose.stellar_btn_return"),
			b -> pressButton(StellarControlMenu.BTN_RETURN_FROM_VANTAGE, true)
		).bounds(x + 178, y + 68, 66, 16)
			.tooltip(Tooltip.create(Component.translatable("gui.galacticpurpose.stellar_tip_land")))
			.build());

		// Row 2 (y+88): Stage 1 Extraction
		this.btnLockSun = this.addRenderableWidget(Button.builder(
			Component.translatable("gui.galacticpurpose.stellar_btn_lock"),
			b -> pressButton(StellarControlMenu.BTN_LOCK_SUN, false)
		).bounds(x + 34, y + 88, 102, 16)
			.tooltip(Tooltip.create(Component.translatable("gui.galacticpurpose.stellar_tip_lock")))
			.build());

		this.btnDestabilize = this.addRenderableWidget(Button.builder(
			Component.translatable("gui.galacticpurpose.stellar_btn_destabilize"),
			b -> pressButton(StellarControlMenu.BTN_DISABLE_STABILIZER, false)
		).bounds(x + 139, y + 88, 105, 16)
			.tooltip(Tooltip.create(Component.translatable("gui.galacticpurpose.stellar_tip_destabilize")))
			.build());

		// Row 3 (y+108): Stage 2 Star Spawner + optional Base Return
		this.btnSpectrum = this.addRenderableWidget(Button.builder(
			Component.translatable("gui.galacticpurpose.stellar_btn_spectrum"),
			b -> pressButton(StellarControlMenu.BTN_CYCLE_SPECTRUM, false)
		).bounds(x + 34, y + 108, 74, 16)
			.tooltip(Tooltip.create(Component.translatable("gui.galacticpurpose.stellar_tip_spectrum")))
			.build());

		this.btnIgnite = this.addRenderableWidget(Button.builder(
			Component.translatable("gui.galacticpurpose.stellar_btn_ignite"),
			b -> pressButton(StellarControlMenu.BTN_IGNITE_STAR, false)
		).bounds(x + 111, y + 108, 92, 16)
			.tooltip(Tooltip.create(Component.translatable("gui.galacticpurpose.stellar_tip_ignite")))
			.build());

		this.btnBackOrigin = this.addRenderableWidget(Button.builder(
			Component.translatable("gui.galacticpurpose.stellar_btn_origin"),
			b -> pressButton(StellarControlMenu.BTN_RETURN_ORIGIN, true)
		).bounds(x + 206, y + 108, 38, 16)
			.tooltip(Tooltip.create(Component.translatable("gui.galacticpurpose.stellar_tip_origin")))
			.build());

		refreshButtonStates();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		refreshButtonStates();
	}

	private void refreshButtonStates() {
		StellarStage stage = this.menu.stellarStage();
		StellarVantageMode vantage = this.menu.vantageMode();
		boolean inWarp = this.menu.isInVantageWarp();
		boolean evActive = this.menu.isEventActive();
		boolean locked = this.menu.isStage1Locked();
		long storedRf = this.menu.energyKilo() * 1_000L;
		boolean hasMatrix = !this.menu.getSlot(0).getItem().isEmpty();
		boolean hasCoil = !this.menu.getSlot(1).getItem().isEmpty();
		boolean hasSeed = !this.menu.getSlot(2).getItem().isEmpty();

		if (this.btnLandOrReturn != null) {
			this.btnLandOrReturn.setMessage(Component.translatable(
				vantage == StellarVantageMode.EARTH_ORBIT_GENESIS
					? "gui.galacticpurpose.stellar_btn_land_earth"
					: "gui.galacticpurpose.stellar_btn_return"
			));
		}

		boolean busy = inWarp || evActive;
		if (this.btnVoid != null) {
			this.btnVoid.active = !busy && vantage != StellarVantageMode.DEEP_VOID_VANTAGE;
		}
		if (this.btnEarthOrbit != null) {
			this.btnEarthOrbit.active = !busy && vantage != StellarVantageMode.EARTH_ORBIT_GENESIS;
		}
		if (this.btnLandOrReturn != null) {
			this.btnLandOrReturn.active = !inWarp && vantage != StellarVantageMode.NONE;
		}
		if (this.btnBackOrigin != null) {
			this.btnBackOrigin.visible = this.menu.hasNonEarthOrigin() && vantage == StellarVantageMode.EARTH_ORBIT_GENESIS;
			this.btnBackOrigin.active = !inWarp && this.btnBackOrigin.visible;
		}
		if (this.btnLockSun != null) {
			this.btnLockSun.active = !busy
				&& vantage == StellarVantageMode.DEEP_VOID_VANTAGE
				&& stage.isDyingSunPresent()
				&& !locked
				&& hasMatrix && hasCoil
				&& storedRf >= StellarEngineeringCalculator.STAGE1_RF_COST;
		}
		if (this.btnDestabilize != null) {
			this.btnDestabilize.active = !busy
				&& vantage == StellarVantageMode.DEEP_VOID_VANTAGE
				&& stage.isDyingSunPresent()
				&& locked
				&& hasMatrix && hasCoil
				&& storedRf >= StellarEngineeringCalculator.STAGE1_RF_COST;
		}
		if (this.btnSpectrum != null) {
			this.btnSpectrum.active = !busy && !stage.hasNewStar();
		}
		if (this.btnIgnite != null) {
			this.btnIgnite.active = !busy
				&& vantage == StellarVantageMode.EARTH_ORBIT_GENESIS
				&& stage == StellarStage.SOLAR_VOIDED_DARKNESS
				&& hasMatrix && hasSeed
				&& storedRf >= StellarEngineeringCalculator.STAGE2_RF_COST;
		}
	}

	private void pressButton(int id, boolean closeAfter) {
		if (this.minecraft != null && this.minecraft.gameMode != null) {
			this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
			if (closeAfter) {
				this.onClose();
			}
		}
	}

	@Override
	protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
		int x = this.leftPos;
		int y = this.topPos;

		g.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF0E1322);
		g.renderOutline(x, y, this.imageWidth, this.imageHeight, 0xFF38BDF8);
		g.fill(x + 4, y + 18, x + this.imageWidth - 4, y + 128, 0xFF080B15);

		// Energy capacitor bar (x+10, y+22, 16x100)
		int bx = x + 10;
		int by = y + 22;
		int bw = 16;
		int bh = 100;
		g.fill(bx, by, bx + bw, by + bh, 0xFF05070D);
		g.renderOutline(bx, by, bw, bh, 0xFF334155);
		float ratio = Math.min(1.0f, Math.max(0.0f, this.menu.energyKilo() / (float) this.menu.capacityKilo()));
		int filled = Math.round((bh - 2) * ratio);
		if (filled > 0) {
			g.fill(bx + 1, by + bh - 1 - filled, bx + bw - 1, by + bh - 1, 0xFF38BDF8);
		}

		// Slot highlights synced with StellarControlMenu coordinates
		drawSlotBox(g, x + 45, y + 23, !this.menu.getSlot(0).getItem().isEmpty() ? 0xFF22C55E : 0xFFA855F7); // Matrix
		drawSlotBox(g, x + 85, y + 23, !this.menu.getSlot(1).getItem().isEmpty() ? 0xFF22C55E : 0xFFEF4444); // Coil
		drawSlotBox(g, x + 125, y + 23, !this.menu.getSlot(2).getItem().isEmpty() ? 0xFF22C55E : 0xFFFACC15); // Seed
		drawSlotBox(g, x + 197, y + 23, 0xFF22D3EE); // RF Battery

		// Guided Step Box (y+52)
		g.fill(x + 34, y + 51, x + 244, y + 64, 0xFF131B2E);
		g.renderOutline(x + 34, y + 51, 210, 13, 0xFF1E3A5F);

		// Pulsing action cue outline on the exact recommended next button!
		Button cue = resolveRecommendedButton();
		if (cue != null && cue.active) {
			int col = (cue == this.btnDestabilize) ? 0xFFEF4444 : 0xFF22C55E;
			g.renderOutline(cue.getX() - 1, cue.getY() - 1, cue.getWidth() + 2, cue.getHeight() + 2, col);
		}

		// Player inventory boxes (x+45, y+141)
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				drawSlotBox(g, x + 45 + col * 18, y + 141 + row * 18, 0xFF2D3748);
			}
		}
		for (int col = 0; col < 9; col++) {
			drawSlotBox(g, x + 45 + col * 18, y + 199, 0xFF2D3748);
		}
	}

	private Button resolveRecommendedButton() {
		if (this.menu.isInVantageWarp() || this.menu.isEventActive()) {
			return null;
		}
		StellarStage st = this.menu.stellarStage();
		StellarVantageMode v = this.menu.vantageMode();
		if (st.isDyingSunPresent()) {
			if (v != StellarVantageMode.DEEP_VOID_VANTAGE) return this.btnVoid;
			return this.menu.isStage1Locked() ? this.btnDestabilize : this.btnLockSun;
		}
		if (st == StellarStage.SOLAR_VOIDED_DARKNESS) {
			return v == StellarVantageMode.EARTH_ORBIT_GENESIS ? this.btnIgnite : this.btnEarthOrbit;
		}
		if (st.hasNewStar() && v != StellarVantageMode.NONE) {
			return this.btnLandOrReturn;
		}
		return null;
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFFACC15, false);
		g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFCBD5E1, false);

		String rfText = this.menu.energyKilo() + "k / " + this.menu.capacityKilo() + "k RF";
		g.drawString(this.font, rfText, 244 - this.font.width(rfText), 6, 0xFF38BDF8, false);

		// Crisp slot labels under slots
		drawTinyLabel(g, "Matrix", 54, 42, 0xFFD8B4FE);
		drawTinyLabel(g, "Coil", 94, 42, 0xFFFCA5A5);
		drawTinyLabel(g, "Seed", 134, 42, 0xFFFDE047);
		drawTinyLabel(g, "RF", 206, 42, 0xFF67E8F9);

		// Dynamic Guidance line inside box (y+54)
		String guidance = buildGuidanceLine();
		g.drawString(this.font, guidance, 38, 54, 0xFFFDE047, false);
	}

	private void drawTinyLabel(GuiGraphics g, String txt, int centerX, int y, int color) {
		g.drawString(this.font, txt, centerX - this.font.width(txt) / 2, y, color, false);
	}

	private String buildGuidanceLine() {
		if (this.menu.isInVantageWarp()) {
			return Component.translatable("gui.galacticpurpose.stellar_guide_warping").getString();
		}
		if (this.menu.isEventActive()) {
			String key = this.menu.eventKind() == 1
				? "gui.galacticpurpose.stellar_guide_swallowing"
				: "gui.galacticpurpose.stellar_guide_igniting";
			return Component.translatable(key, this.menu.eventProgressPct()).getString();
		}
		StellarStage st = this.menu.stellarStage();
		StellarVantageMode v = this.menu.vantageMode();
		if (st.isDyingSunPresent()) {
			if (v != StellarVantageMode.DEEP_VOID_VANTAGE) {
				return Component.translatable("gui.galacticpurpose.stellar_guide_go_void").getString();
			}
			return this.menu.isStage1Locked()
				? Component.translatable("gui.galacticpurpose.stellar_guide_overload").getString()
				: Component.translatable("gui.galacticpurpose.stellar_guide_lock").getString();
		}
		if (st == StellarStage.SOLAR_VOIDED_DARKNESS) {
			if (v != StellarVantageMode.EARTH_ORBIT_GENESIS) {
				return Component.translatable("gui.galacticpurpose.stellar_guide_go_earth").getString();
			}
			return Component.translatable(
				"gui.galacticpurpose.stellar_guide_ignite",
				Component.translatable(this.menu.spectrum().translationKey()).getString()
			).getString();
		}
		if (v != StellarVantageMode.NONE) {
			return Component.translatable("gui.galacticpurpose.stellar_guide_land_earth").getString();
		}
		return Component.translatable("gui.galacticpurpose.stellar_guide_heal", this.menu.earthRestorationPct()).getString();
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		this.renderTooltip(g, mouseX, mouseY);
	}

	private static void drawSlotBox(GuiGraphics g, int x, int y, int borderColor) {
		g.fill(x, y, x + 18, y + 18, borderColor);
		g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF0A0F1D);
	}
}
