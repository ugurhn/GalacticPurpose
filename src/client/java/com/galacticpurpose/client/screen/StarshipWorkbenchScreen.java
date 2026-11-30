package com.galacticpurpose.client.screen;

import com.galacticpurpose.block.StarshipWorkbenchBlockEntity;
import com.galacticpurpose.menu.StarshipWorkbenchMenu;
import com.galacticpurpose.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 9x6x9 Multiblock Starship Shipyard Console Screen displaying:
 * - Left: Horizon Lander blueprint silhouette + 8 ghost module slots
 * - Right: 9x6x9 Shipyard multiblock status (with exact missing block/coordinate diagnostics!),
 *          RF Capacitor bar + Power Cell intake slot, and Assemble Starship trigger button
 *          that auto-closes the console so you can watch the full 3D laser-welding spectacle!
 */
public class StarshipWorkbenchScreen extends AbstractContainerScreen<StarshipWorkbenchMenu> {
	private Button assembleButton;

	public StarshipWorkbenchScreen(StarshipWorkbenchMenu menu, Inventory inv, Component title) {
		super(menu, inv, title);
		this.imageWidth = 212;
		this.imageHeight = 214;
		this.titleLabelX = 10;
		this.titleLabelY = 6;
		this.inventoryLabelX = 26;
		this.inventoryLabelY = 119;
	}

	@Override
	protected void init() {
		super.init();
		this.assembleButton = this.addRenderableWidget(
			Button.builder(Component.translatable("gui.galacticpurpose.shipyard_assemble_btn"), btn -> {
				if (this.minecraft != null && this.minecraft.gameMode != null) {
					boolean willStart = this.menu.canStartFabrication(this.minecraft.player);
					this.minecraft.gameMode.handleInventoryButtonClick(
						this.menu.containerId, StarshipWorkbenchMenu.BTN_START_FABRICATION
					);
					// Step back automatically so the player watches the 8-second 3D laser welding spectacle unobstructed!
					if (willStart) {
						this.onClose();
					}
				}
			}).bounds(this.leftPos + 114, this.topPos + 88, 86, 20).build()
		);
		updateButtonState();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		updateButtonState();
	}

	private void updateButtonState() {
		if (this.assembleButton == null || this.minecraft == null) {
			return;
		}
		if (this.menu.isFabricating()) {
			int pct = Math.round((this.menu.fabTicks() / (float) StarshipWorkbenchBlockEntity.FABRICATION_TICKS) * 100.0f);
			this.assembleButton.setMessage(Component.translatable("gui.galacticpurpose.shipyard_welding_pct", pct));
			this.assembleButton.active = false;
		} else if (this.menu.isBayOccupied()) {
			this.assembleButton.setMessage(Component.translatable("gui.galacticpurpose.shipyard_bay_service"));
			this.assembleButton.active = false;
		} else {
			this.assembleButton.setMessage(Component.translatable("gui.galacticpurpose.shipyard_assemble_btn"));
			this.assembleButton.active = this.menu.canStartFabrication(this.minecraft.player);
		}
	}

	@Override
	protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
		int x = this.leftPos;
		int y = this.topPos;
		boolean valid = this.menu.isMultiblockValid();
		boolean fab = this.menu.isFabricating();
		boolean creative = this.minecraft != null && this.minecraft.player != null && this.minecraft.player.isCreative();

		g.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF0A101E);
		g.renderOutline(x, y, this.imageWidth, this.imageHeight, valid ? 0xFF38BDF8 : 0xFFF59E0B);
		g.fill(x + 8, y + 16, x + 204, y + 114, 0xFF0E1728);
		g.renderOutline(x + 8, y + 16, 196, 98, 0xFF1D3557);

		// Left Blueprint grid & stylized Horizon Lander silhouette
		for (int gx = x + 16; gx < x + 110; gx += 12) {
			g.fill(gx, y + 17, gx + 1, y + 113, 0x1838BDF8);
		}
		for (int gy = y + 24; gy < y + 113; gy += 12) {
			g.fill(x + 9, gy, x + 110, gy + 1, 0x1838BDF8);
		}
		g.fill(x + 54, y + 20, x + 78, y + 106, 0x2638BDF8);
		g.fill(x + 24, y + 54, x + 108, y + 86, 0x2238BDF8);
		g.fill(x + 66, y + 26, x + 67, y + 98, 0x8838BDF8);
		g.fill(x + 34, y + 50, x + 98, y + 51, 0x8838BDF8);
		g.fill(x + 34, y + 74, x + 98, y + 75, 0x8838BDF8);

		for (int i = 0; i < StarshipWorkbenchMenu.INPUT_SLOTS; i++) {
			int sx = x + StarshipWorkbenchMenu.SLOT_COORDS[i][0] - 1;
			int sy = y + StarshipWorkbenchMenu.SLOT_COORDS[i][1] - 1;
			ItemStack cur = this.menu.getSlot(i).getItem();
			int req = StarshipWorkbenchMenu.REQUIRED_COUNTS[i];
			boolean met = StarshipWorkbenchMenu.matchesSlot(i, cur) && cur.getCount() >= req;
			int border = met ? 0xFF22C55E : 0xFF3B527A;
			g.fill(sx, sy, sx + 18, sy + 18, 0xFF152035);
			g.renderOutline(sx, sy, 18, 18, border);
			if (cur.isEmpty()) {
				g.renderFakeItem(new ItemStack(StarshipWorkbenchMenu.requiredItem(i)), sx + 1, sy + 1);
				g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xA0101828);
			}
			String badge = "x" + req;
			g.drawString(this.font, badge, sx + 18 - this.font.width(badge), sy - 7, met ? 0xFF4ADE80 : 0xFF94A3B8, false);
		}

		// Right-side Shipyard Control Panel divider
		g.fill(x + 111, y + 18, x + 112, y + 112, 0xFF1E3A5F);

		// Power Cell Intake Slot (174, 22) with subtle ghost battery icon when empty
		drawSlot(g, x + 173, y + 21);
		if (this.menu.getSlot(StarshipWorkbenchMenu.POWER_SLOT_INDEX).getItem().isEmpty()) {
			g.renderFakeItem(new ItemStack(ModItems.LEAD_ENERGY_CELL), x + 174, y + 22);
			g.fill(x + 174, y + 22, x + 190, y + 38, 0xA8101828);
		}

		// RF Capacitor Bar (52px wide beside cell slot)
		int barX = x + 115;
		int barY = y + 32;
		int barW = 52;
		int barH = 7;
		float energyRatio = creative ? 1.0f : Mth.clamp(this.menu.energyK() / (float) this.menu.capacityK(), 0.0f, 1.0f);
		boolean enoughRf = creative || this.menu.energyK() * 1_000L >= StarshipWorkbenchBlockEntity.FABRICATION_RF_COST;
		g.fill(barX, barY, barX + barW, barY + barH, 0xFF152035);
		g.fill(barX, barY, barX + Math.round(barW * energyRatio), barY + barH, enoughRf ? 0xFF22C55E : 0xFFF59E0B);
		g.renderOutline(barX, barY, barW, barH, 0xFF334155);

		// Live Fabrication Laser Welding Progress Bar (above button)
		if (fab) {
			float prog = Mth.clamp(this.menu.fabTicks() / (float) StarshipWorkbenchBlockEntity.FABRICATION_TICKS, 0.0f, 1.0f);
			g.fill(x + 115, y + 77, x + 199, y + 83, 0xFF152035);
			g.fill(x + 115, y + 77, x + 115 + Math.round(84 * prog), y + 83, 0xFF38BDF8);
			g.renderOutline(x + 115, y + 77, 84, 6, 0xFF38BDF8);
		}

		// Player inventory & hotbar
		for (int r = 0; r < 3; r++) {
			for (int c = 0; c < 9; c++) {
				drawSlot(g, x + 25 + c * 18, y + 129 + r * 18);
			}
		}
		for (int c = 0; c < 9; c++) {
			drawSlot(g, x + 25 + c * 18, y + 187);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
		g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFFACC15, false);
		g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF94A3B8, false);

		boolean creative = this.minecraft != null && this.minecraft.player != null && this.minecraft.player.isCreative();
		if (creative) {
			g.drawString(this.font, Component.translatable("gui.galacticpurpose.shipyard_rf_creative"), 115, 21, 0xFF4ADE80, false);
		} else {
			String rfLabel = this.menu.energyK() + "k / 100k";
			boolean enoughRf = this.menu.energyK() * 1_000L >= StarshipWorkbenchBlockEntity.FABRICATION_RF_COST;
			g.drawString(this.font, rfLabel, 115, 21, enoughRf ? 0xFF4ADE80 : 0xFFFACC15, false);
		}

		if (!this.menu.isMultiblockValid()) {
			g.drawString(this.font, Component.translatable("gui.galacticpurpose.shipyard_status_incomplete"), 115, 46, 0xFFEF4444, false);
			g.drawString(this.font, Component.translatable("gui.galacticpurpose.shipyard_wand_hint"), 115, 57, 0xFFFACC15, false);
			StarshipWorkbenchBlockEntity be = this.menu.blockEntity();
			if (be != null && !be.missingBlockKey().isEmpty()) {
				BlockPos abs = be.getBlockPos().offset(be.missingOffset());
				String coord = abs.getX() + "," + abs.getY() + "," + abs.getZ();
				g.drawString(this.font, coord, 115, 68, 0xFFF87171, false);
			}
		} else if (this.menu.isBayOccupied()) {
			g.drawString(this.font, Component.translatable("gui.galacticpurpose.shipyard_status_ready"), 115, 48, 0xFF4ADE80, false);
			g.drawString(this.font, Component.translatable("gui.galacticpurpose.shipyard_service_active"), 115, 59, 0xFF38BDF8, false);
		} else {
			g.drawString(this.font, Component.translatable("gui.galacticpurpose.shipyard_status_ready"), 115, 48, 0xFF4ADE80, false);
			g.drawString(
				this.font,
				Component.translatable(this.menu.hasAllModules()
					? "gui.galacticpurpose.workbench_ready"
					: "gui.galacticpurpose.workbench_hint"),
				115, 59,
				this.menu.hasAllModules() ? 0xFF4ADE80 : 0xFF94A3B8,
				false
			);
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		int x = this.leftPos;
		int y = this.topPos;
		for (int i = 0; i < StarshipWorkbenchMenu.INPUT_SLOTS; i++) {
			int sx = x + StarshipWorkbenchMenu.SLOT_COORDS[i][0] - 1;
			int sy = y + StarshipWorkbenchMenu.SLOT_COORDS[i][1] - 1;
			if (mouseX >= sx && mouseX <= sx + 18 && mouseY >= sy && mouseY <= sy + 18 && this.menu.getSlot(i).getItem().isEmpty()) {
				Item reqItem = StarshipWorkbenchMenu.requiredItem(i);
				int reqCount = StarshipWorkbenchMenu.REQUIRED_COUNTS[i];
				g.renderComponentTooltip(this.font, List.of(
					reqItem.getDescription().copy().withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
					Component.literal("x" + reqCount).withStyle(ChatFormatting.YELLOW)
				), mouseX, mouseY);
				return;
			}
		}
		// Power Cell slot hover tooltip when empty
		if (mouseX >= x + 173 && mouseX <= x + 191 && mouseY >= y + 21 && mouseY <= y + 39
			&& this.menu.getSlot(StarshipWorkbenchMenu.POWER_SLOT_INDEX).getItem().isEmpty()) {
			g.renderComponentTooltip(this.font, List.of(
				Component.translatable("tooltip.galacticpurpose.shipyard_power_slot").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				Component.translatable("tooltip.galacticpurpose.shipyard_power_slot_sub").withStyle(ChatFormatting.GRAY)
			), mouseX, mouseY);
			return;
		}
		// Exact missing block tooltip when hovering the incomplete status area
		if (!this.menu.isMultiblockValid()
			&& mouseX >= x + 113 && mouseX <= x + 202 && mouseY >= y + 44 && mouseY <= y + 82) {
			StarshipWorkbenchBlockEntity be = this.menu.blockEntity();
			if (be != null && !be.missingBlockKey().isEmpty()) {
				BlockPos abs = be.getBlockPos().offset(be.missingOffset());
				g.renderComponentTooltip(this.font, List.of(
					Component.translatable(
						"gui.galacticpurpose.shipyard_missing_block",
						Component.translatable(be.missingBlockKey())
					).withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
					Component.literal("XYZ: " + abs.getX() + ", " + abs.getY() + ", " + abs.getZ()).withStyle(ChatFormatting.YELLOW),
					Component.translatable("gui.galacticpurpose.shipyard_wand_hint").withStyle(ChatFormatting.AQUA)
				), mouseX, mouseY);
				return;
			}
		}
		this.renderTooltip(g, mouseX, mouseY);
	}

	private static void drawSlot(GuiGraphics g, int x, int y) {
		g.fill(x, y, x + 18, y + 18, 0xFF152035);
		g.renderOutline(x, y, 18, 18, 0xFF283750);
	}
}
