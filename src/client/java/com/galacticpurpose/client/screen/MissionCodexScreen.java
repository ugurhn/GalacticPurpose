package com.galacticpurpose.client.screen;

import com.galacticpurpose.client.hud.ClientClimateState;
import com.galacticpurpose.client.hud.ClientMarsState;
import com.galacticpurpose.client.hud.ClientProgressionState;
import com.galacticpurpose.client.hud.ClientStellarState;
import com.galacticpurpose.client.render.WormholeHologramRenderer;
import com.galacticpurpose.progression.MissionProgress;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.stellar.StellarStage;
import com.galacticpurpose.terraforming.MarsMagnetosphereRules;
import com.galacticpurpose.terraforming.MarsProgressSnapshot;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import com.galacticpurpose.wormhole.WormholeTier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Sci-Fi Flight Operations Tablet (HUD / FUI) Mission Codex for Galactic Purpose.
 *
 * <p>UX highlights:
 * <ul>
 *   <li>Auto-opens directly on the player's current active progression chapter!</li>
 *   <li>Custom sleek dark-slate FUI sidebar rail with scaled item icons & live completion/active indicators (zero vanilla gray buttons).</li>
 *   <li>Persistent top Command Bar with 6-segment mission progress tracker, live next-step directive, and 1-click "Active Act" jump.</li>
 *   <li>Clickable Overview act cards + clickable item icons on every page that jump straight to their recipe.</li>
 *   <li>Visual Quick-Pick Icon Grid on the Recipes page (1-click access to all 29 mod recipes + mouse wheel / keyboard support).</li>
 * </ul>
 */
public class MissionCodexScreen extends Screen {
	private static final int CHAPTER_COUNT = 9;

	// Design tokens (UI/UX Pro Max: HUD / Sci-Fi FUI dark palette, >=4.5:1 text contrast)
	private static final int COL_BG_SHELL = 0xF4080C15;
	private static final int COL_BG_HEADER = 0xFF0D1526;
	private static final int COL_BG_RAIL = 0xFF070B13;
	private static final int COL_BG_CARD = 0xCC111A2C;
	private static final int COL_BG_CARD_ALT = 0xCC152238;
	private static final int COL_BG_SLOT = 0xFF172236;
	private static final int COL_BORDER = 0xFF1E3250;
	private static final int COL_CYAN = 0xFF38BDF8;
	private static final int COL_GOLD = 0xFFFACC15;
	private static final int COL_GREEN = 0xFF22C55E;
	private static final int COL_RED = 0xFFEF4444;
	private static final int COL_ORANGE = 0xFFF97316;
	private static final int COL_PURPLE = 0xFFA855F7;
	private static final int COL_TEXT_PRIMARY = 0xFFF8FAFC;
	private static final int COL_TEXT_SECONDARY = 0xFFCBD5E1;
	private static final int COL_TEXT_MUTED = 0xFF94A3B8;

	private record VisualRecipe(String titleKey, Item result, int resultCount, Item[] grid9) {
	}

	private record HoverItem(int x, int y, int size, ItemStack stack, int recipeIndex) {
	}

	private record ClickZone(int x, int y, int w, int h, Runnable action, Component hoverTip) {
		boolean contains(double mx, double my) {
			return mx >= x && mx <= x + w && my >= y && my <= y + h;
		}
	}

	private static List<VisualRecipe> recipes;

	private int selectedChapter;
	private int selectedRecipe = 0;
	private int leftPos;
	private int topPos;
	private int panelW;
	private int panelH;

	private final List<HoverItem> hoverItems = new ArrayList<>();
	private final List<ClickZone> clickZones = new ArrayList<>();

	public MissionCodexScreen() {
		super(Component.translatable("codex.galacticpurpose.title"));
		this.selectedChapter = resolveActiveChapterIndex();
	}

	public static void open() {
		Minecraft.getInstance().setScreen(new MissionCodexScreen());
	}

	/**
	 * Computes the exact Codex chapter matching the player's current active progression stage!
	 */
	public static int resolveActiveChapterIndex() {
		MissionProgress.Objective obj = ClientProgressionState.resolveLiveObjective();
		int flags = ClientProgressionState.flags();
		StellarStage stellar = ClientStellarState.stage();
		int act = obj.actNumber();
		if (act >= 1 && act <= 5) {
			return act;
		}
		// Act 6 splits cleanly into Ch6 (Aether Reactor & Ark Colossus) vs Ch7 (Stellar Rebirth & Earth Restore)
		boolean inStellarRebirth = MissionProgress.has(flags, MissionProgress.BIT_BOSS_COLOSSUS)
			|| stellar != StellarStage.DYING_RED_GIANT;
		return inStellarRebirth ? 7 : 6;
	}

	/**
	 * Computes a live milestone-aware Next Objective translation key so players never feel lost!
	 */
	public static String resolveCurrentObjectiveKey() {
		return ClientProgressionState.resolveLiveObjective().translationKey();
	}

	private static List<VisualRecipe> getRecipes() {
		if (recipes == null) {
			Item lead = ModItems.LEAD_INGOT;
			Item glass = Items.GLASS;
			Item lGlass = ModBlocks.LEADED_GLASS.asItem();
			Item concrete = ModBlocks.LEAD_CONCRETE.asItem();
			Item iron = Items.IRON_INGOT;
			Item copper = Items.COPPER_INGOT;
			Item copperBlk = Items.COPPER_BLOCK;
			Item red = Items.REDSTONE;
			Item redBlk = Items.REDSTONE_BLOCK;
			Item gold = Items.GOLD_INGOT;
			Item dia = Items.DIAMOND;
			Item blaze = Items.BLAZE_POWDER;
			Item ame = Items.AMETHYST_SHARD;
			Item hull = ModBlocks.STARSHIP_HULL_PLATING.asItem();
			Item arkTi = ModItems.ARK_TITANIUM_INGOT;
			Item aether = ModItems.AETHERIUM_CRYSTAL;
			Item a = Items.AIR;

			recipes = List.of(
				new VisualRecipe("block.galacticpurpose.solar_flux_generator", ModBlocks.SOLAR_FLUX_GENERATOR.asItem(), 1,
					new Item[]{glass, glass, glass, copper, red, copper, lead, iron, lead}),
				new VisualRecipe("block.galacticpurpose.flux_cable", ModBlocks.FLUX_CABLE.asItem(), 8,
					new Item[]{a, a, a, copper, red, copper, lead, lead, lead}),
				new VisualRecipe("block.galacticpurpose.superconductor_cable", ModBlocks.SUPERCONDUCTOR_CABLE.asItem(), 8,
					new Item[]{ModBlocks.FLUX_CABLE.asItem(), ModItems.QUANTUM_CRYSTAL, ModBlocks.FLUX_CABLE.asItem(),
						arkTi, redBlk, arkTi,
						ModBlocks.FLUX_CABLE.asItem(), ModItems.QUANTUM_CRYSTAL, ModBlocks.FLUX_CABLE.asItem()}),
				new VisualRecipe("item.galacticpurpose.lead_energy_cell", ModItems.LEAD_ENERGY_CELL, 1,
					new Item[]{a, copper, a, lead, red, lead, lead, red, lead}),
				new VisualRecipe("item.galacticpurpose.ignis_energy_cell", ModItems.IGNIS_ENERGY_CELL, 1,
					new Item[]{ModItems.IGNIS_INGOT, redBlk, ModItems.IGNIS_INGOT,
						ModItems.IGNIS_INGOT, ModItems.LEAD_ENERGY_CELL, ModItems.IGNIS_INGOT,
						ModItems.IGNIS_INGOT, gold, ModItems.IGNIS_INGOT}),
				new VisualRecipe("item.galacticpurpose.quantum_energy_cell", ModItems.QUANTUM_ENERGY_CELL, 1,
					new Item[]{ModItems.QUANTUM_CRYSTAL, redBlk, ModItems.QUANTUM_CRYSTAL,
						ModItems.QUANTUM_CRYSTAL, ModItems.IGNIS_ENERGY_CELL, ModItems.QUANTUM_CRYSTAL,
						ModItems.QUANTUM_CRYSTAL, dia, ModItems.QUANTUM_CRYSTAL}),
				new VisualRecipe("item.galacticpurpose.cryo_coolant_canister", ModItems.CRYO_COOLANT_CANISTER, 2,
					new Item[]{a, copper, a, lead, Items.BLUE_ICE, lead, lead, Items.PACKED_ICE, lead}),
				new VisualRecipe("block.galacticpurpose.starship_workbench", ModBlocks.STARSHIP_WORKBENCH.asItem(), 1,
					new Item[]{hull, ModBlocks.REINFORCED_VIEWPORT_GLASS.asItem(), hull,
						iron, Items.CRAFTING_TABLE, iron,
						lead, redBlk, lead}),
				new VisualRecipe("block.galacticpurpose.magnetosphere_tower", ModBlocks.MAGNETOSPHERE_TOWER.asItem(), 1,
					new Item[]{copperBlk, ModItems.MARTIAN_MAGNETO_CORE, copperBlk,
						concrete, redBlk, concrete,
						iron, ModItems.LEAD_ENERGY_CELL, iron}),
				new VisualRecipe("block.galacticpurpose.lead_concrete", concrete, 8,
					new Item[]{lead, Items.GRAVEL, lead, Items.GRAVEL, Items.SAND, Items.GRAVEL, lead, Items.GRAVEL, lead}),
				new VisualRecipe("block.galacticpurpose.leaded_door", ModBlocks.LEADED_DOOR.asItem(), 1,
					new Item[]{concrete, lGlass, a, concrete, lead, a, concrete, lead, a}),
				new VisualRecipe("block.galacticpurpose.thermal_heater", ModBlocks.THERMAL_HEATER.asItem(), 1,
					new Item[]{iron, copper, iron, blaze, Items.FURNACE, blaze, iron, red, iron}),
				new VisualRecipe("block.galacticpurpose.bio_distiller", ModBlocks.BIO_DISTILLER.asItem(), 1,
					new Item[]{lead, glass, lead, iron, Items.BREWING_STAND, iron, red, copper, red}),
				new VisualRecipe("block.galacticpurpose.deep_space_telescope", ModBlocks.DEEP_SPACE_TELESCOPE.asItem(), 1,
					new Item[]{a, lGlass, a, iron, Items.SPYGLASS, iron, lead, redBlk, lead}),
				new VisualRecipe("block.galacticpurpose.wormhole_core", ModBlocks.WORMHOLE_CORE.asItem(), 1,
					new Item[]{concrete, Items.ENDER_EYE, concrete, dia, ModItems.EXOTIC_BIO_FUEL, dia, concrete, redBlk, concrete}),
				new VisualRecipe("block.galacticpurpose.wormhole_stabilizer_pylon", ModBlocks.WORMHOLE_STABILIZER_PYLON.asItem(), 2,
					new Item[]{concrete, ame, concrete, ame, copperBlk, ame, concrete, redBlk, concrete}),
				new VisualRecipe("block.galacticpurpose.wormhole_injector", ModBlocks.WORMHOLE_INJECTOR.asItem(), 1,
					new Item[]{concrete, copperBlk, concrete, redBlk, dia, redBlk, concrete, copperBlk, concrete}),
				new VisualRecipe("item.galacticpurpose.wormhole_cargo_drone", ModItems.WORMHOLE_CARGO_DRONE, 1,
					new Item[]{hull, ModBlocks.REINFORCED_VIEWPORT_GLASS.asItem(), hull,
						lead, ModBlocks.STARSHIP_CARGO_LOCKER.asItem(), lead,
						Items.ENDER_EYE, redBlk, Items.ENDER_EYE}),
				new VisualRecipe("item.galacticpurpose.thermal_chestplate", ModItems.THERMAL_CHESTPLATE, 1,
					new Item[]{gold, a, gold, lead, blaze, lead, lead, gold, lead}),
				new VisualRecipe("item.galacticpurpose.pressure_chestplate", ModItems.PRESSURE_CHESTPLATE, 1,
					new Item[]{copper, a, copper, lead, copper, lead, copper, lead, copper}),
				new VisualRecipe("item.galacticpurpose.ignis_thermal_blade", ModItems.IGNIS_THERMAL_BLADE, 1,
					new Item[]{a, ModItems.THERMIUM_CRYSTAL, a, a, ModItems.IGNIS_INGOT, a, a, ModItems.BIO_CHITIN, a}),
				new VisualRecipe("item.galacticpurpose.abyssal_harpoon", ModItems.ABYSSAL_HARPOON, 1,
					new Item[]{a, ModItems.ABYSSAL_SCALE, ModItems.ABYSSAL_SCALE,
						a, ModBlocks.PRESSURE_HULL_PLATING.asItem(), ModItems.ABYSSAL_SCALE,
						ModItems.BIO_CHITIN, a, a}),
				new VisualRecipe("item.galacticpurpose.quantum_core", ModItems.QUANTUM_CORE, 1,
					new Item[]{concrete, ModItems.QUANTUM_CRYSTAL, concrete,
						ModItems.FUSION_CORE, ModItems.BIO_STABILIZER, ModItems.SINGULARITY_LENS,
						concrete, redBlk, concrete}),
				new VisualRecipe("block.galacticpurpose.ship_assembly_pad", ModBlocks.SHIP_ASSEMBLY_PAD.asItem(), 1,
					new Item[]{hull, hull, hull, copperBlk, redBlk, copperBlk, hull, hull, hull}),
				new VisualRecipe("item.galacticpurpose.starship_fuel_cell", ModItems.STARSHIP_FUEL_CELL, 2,
					new Item[]{a, copper, a, lead, ModItems.EXOTIC_BIO_FUEL, lead, a, copper, a}),
				new VisualRecipe("block.galacticpurpose.aether_reactor_core", ModBlocks.AETHER_REACTOR_CORE.asItem(), 1,
					new Item[]{arkTi, aether, arkTi, aether, ModItems.QUANTUM_CORE, aether, arkTi, redBlk, arkTi}),
				new VisualRecipe("block.galacticpurpose.stellar_control_console", ModBlocks.STELLAR_CONTROL_CONSOLE.asItem(), 1,
					new Item[]{arkTi, ModBlocks.REINFORCED_VIEWPORT_GLASS.asItem(), arkTi,
						aether, ModItems.STELLAR_SINGULARITY_MATRIX, aether,
						arkTi, ModBlocks.STARSHIP_HELM.asItem(), arkTi}),
				new VisualRecipe("item.galacticpurpose.singularity_destabilizer_coil", ModItems.SINGULARITY_DESTABILIZER_COIL, 1,
					new Item[]{arkTi, ModItems.QUANTUM_CRYSTAL, arkTi,
						ModItems.QUANTUM_CRYSTAL, ModBlocks.AETHER_REACTOR_COIL.asItem(), ModItems.QUANTUM_CRYSTAL,
						arkTi, redBlk, arkTi}),
				new VisualRecipe("item.galacticpurpose.protostar_ignition_seed", ModItems.PROTOSTAR_IGNITION_SEED, 1,
					new Item[]{aether, ModItems.FUSION_CORE, aether,
						ModItems.THERMIUM_CRYSTAL, ModItems.QUANTUM_CORE, ModItems.THERMIUM_CRYSTAL,
						aether, arkTi, aether}),
				new VisualRecipe("block.galacticpurpose.ark_biosphere_core", ModBlocks.ARK_BIOSPHERE_CORE.asItem(), 1,
					new Item[]{arkTi, ModBlocks.REINFORCED_VIEWPORT_GLASS.asItem(), arkTi,
						ModBlocks.SANCTUARY_BLOSSOM.asItem(), ModItems.BIO_STABILIZER, ModItems.AETHER_FRUIT,
						arkTi, aether, arkTi})
			);
		}
		return recipes;
	}

	private static int findRecipeIndex(Item item) {
		List<VisualRecipe> list = getRecipes();
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i).result() == item) {
				return i;
			}
		}
		return -1;
	}

	private static Item tabIcon(int chapter) {
		return switch (chapter) {
			case 0 -> ModItems.MISSION_CODEX;
			case 1 -> ModBlocks.SOLAR_TELEMETRY_MONITOR.asItem();
			case 2 -> ModBlocks.THERMAL_HEATER.asItem();
			case 3 -> ModBlocks.MAGNETOSPHERE_TOWER.asItem();
			case 4 -> ModBlocks.WORMHOLE_CORE.asItem();
			case 5 -> ModItems.QUANTUM_CORE;
			case 6 -> ModBlocks.AETHER_REACTOR_CORE.asItem();
			case 7 -> ModBlocks.STELLAR_CONTROL_CONSOLE.asItem();
			default -> ModBlocks.STARSHIP_WORKBENCH.asItem();
		};
	}

	@Override
	protected void init() {
		this.panelW = Math.min(454, this.width - 10);
		this.panelH = Math.min(266, this.height - 10);
		this.leftPos = (this.width - this.panelW) / 2;
		this.topPos = (this.height - this.panelH) / 2;
	}

	private void selectChapter(int chapter) {
		this.selectedChapter = Math.max(0, Math.min(CHAPTER_COUNT - 1, chapter));
		playClickSound();
	}

	private void openRecipeFor(int recipeIdx) {
		List<VisualRecipe> list = getRecipes();
		if (recipeIdx >= 0 && recipeIdx < list.size()) {
			this.selectedRecipe = recipeIdx;
			this.selectedChapter = 8;
			playClickSound();
		}
	}

	private void playClickSound() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0) {
			for (ClickZone zone : this.clickZones) {
				if (zone.contains(mouseX, mouseY)) {
					zone.action().run();
					return true;
				}
			}
			for (HoverItem hi : this.hoverItems) {
				if (hi.recipeIndex() >= 0
					&& mouseX >= hi.x() && mouseX <= hi.x() + hi.size()
					&& mouseY >= hi.y() && mouseY <= hi.y() + hi.size()) {
					openRecipeFor(hi.recipeIndex());
					return true;
				}
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (this.selectedChapter == 8 && Math.abs(scrollY) > 0.01) {
			List<VisualRecipe> list = getRecipes();
			int delta = scrollY > 0 ? -1 : 1;
			this.selectedRecipe = (this.selectedRecipe + delta + list.size()) % list.size();
			playClickSound();
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_9) {
			selectChapter(keyCode - GLFW.GLFW_KEY_1);
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_UP) {
			selectChapter((this.selectedChapter - 1 + CHAPTER_COUNT) % CHAPTER_COUNT);
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_DOWN) {
			selectChapter((this.selectedChapter + 1) % CHAPTER_COUNT);
			return true;
		}
		if (this.selectedChapter == 8 && (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT)) {
			List<VisualRecipe> list = getRecipes();
			int delta = keyCode == GLFW.GLFW_KEY_LEFT ? -1 : 1;
			this.selectedRecipe = (this.selectedRecipe + delta + list.size()) % list.size();
			playClickSound();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		// Clean deep dark space backdrop scrim (zero distracting vanilla blur jitter)
		g.fill(0, 0, this.width, this.height, 0xA804070E);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		this.hoverItems.clear();
		this.clickZones.clear();
		super.render(g, mouseX, mouseY, partialTick);

		int x = this.leftPos;
		int y = this.topPos;
		int w = this.panelW;
		int h = this.panelH;

		int activeChapter = resolveActiveChapterIndex();
		MissionProgress.Objective liveObj = ClientProgressionState.resolveLiveObjective();
		int flags = ClientProgressionState.flags();
		StellarStage stellar = ClientStellarState.stage();

		// 1. Main Sci-Fi Tablet Shell + FUI Corner Reticle Brackets
		g.fill(x, y, x + w, y + h, COL_BG_SHELL);
		g.renderOutline(x, y, w, h, COL_BORDER);
		drawCornerBrackets(g, x, y, w, h, COL_CYAN);

		// 2. Top Command Header Bar (24px)
		g.fill(x + 1, y + 1, x + w - 1, y + 24, COL_BG_HEADER);
		g.fill(x + 1, y + 24, x + w - 1, y + 25, COL_BORDER);
		// Animated subtle cyan telemetry scan pulse along header divider
		int scanX = x + 4 + (int) (((System.currentTimeMillis() / 18L) % Math.max(20, w - 48)));
		g.fill(scanX, y + 24, Math.min(x + w - 2, scanX + 38), y + 25, 0xAA38BDF8);

		drawScaledIcon(g, x + 7, y + 6, new ItemStack(ModItems.MISSION_CODEX), 0.75f);
		g.drawString(this.font, this.title, x + 23, y + 8, COL_GOLD, true);

		// 6-Segment Live Mission Progress Bar in top header
		int completedActs = 0;
		for (int a = 0; a < 6; a++) {
			if (MissionProgress.evaluateActStatus(a, flags, liveObj, stellar) == MissionProgress.ActStatus.COMPLETED) {
				completedActs++;
			}
		}
		int barStartX = x + 122;
		int barY = y + 10;
		for (int a = 0; a < 6; a++) {
			MissionProgress.ActStatus st = MissionProgress.evaluateActStatus(a, flags, liveObj, stellar);
			int segCol = switch (st) {
				case COMPLETED -> COL_GREEN;
				case ACTIVE -> COL_GOLD;
				case UPCOMING -> 0xFF233552;
			};
			int sx = barStartX + a * 16;
			g.fill(sx, barY, sx + 13, barY + 5, segCol);
			if (st == MissionProgress.ActStatus.ACTIVE) {
				g.renderOutline(sx - 1, barY - 1, 15, 7, 0xAAFFFFFF);
			}
		}
		g.drawString(this.font, completedActs + "/6", barStartX + 100, y + 8, completedActs == 6 ? COL_GREEN : COL_TEXT_SECONDARY, false);

		// Quick "Active Act" Jump Pill (shown whenever browsing another chapter!)
		int closeX = x + w - 20;
		if (this.selectedChapter != activeChapter) {
			Component jumpTxt = Component.literal("★ ").append(Component.translatable("codex.galacticpurpose.btn.jump_active"));
			int jw = this.font.width(jumpTxt) + 12;
			int jx = closeX - jw - 5;
			int jy = y + 5;
			drawFuiPillButton(g, jx, jy, jw, 15, jumpTxt, COL_GOLD, 0xFF261E0A, mouseX, mouseY,
				() -> selectChapter(activeChapter), null);
		}

		// Close [×] Button
		boolean closeHover = mouseX >= closeX && mouseX <= closeX + 15 && mouseY >= y + 5 && mouseY <= y + 20;
		g.fill(closeX, y + 5, closeX + 15, y + 20, closeHover ? 0xCC7F1D1D : 0x88162238);
		g.renderOutline(closeX, y + 5, 15, 15, closeHover ? COL_RED : COL_BORDER);
		g.drawCenteredString(this.font, "×", closeX + 8, y + 8, closeHover ? 0xFFFFFFFF : COL_TEXT_MUTED);
		this.clickZones.add(new ClickZone(closeX, y + 5, 15, 15, this::onClose, null));

		// 3. Left Sleek FUI Navigation Rail (114px wide, ZERO vanilla gray buttons!)
		int railX = x + 1;
		int railW = 114;
		g.fill(railX, y + 25, railX + railW, y + h - 1, COL_BG_RAIL);
		g.fill(railX + railW, y + 25, railX + railW + 1, y + h - 1, COL_BORDER);

		int navItemW = railW - 8;
		int navStartY = y + 29;
		int navStepY = 25;
		for (int i = 0; i < CHAPTER_COUNT; i++) {
			final int chapterIdx = i;
			int nx = railX + 4;
			int ny = navStartY + i * navStepY;
			int nh = 22;
			boolean selected = (this.selectedChapter == i);
			boolean hovered = mouseX >= nx && mouseX <= nx + navItemW && mouseY >= ny && mouseY <= ny + nh;
			boolean isLiveActive = (i == activeChapter);
			MissionProgress.ActStatus actStatus = actStatusForChapter(i, flags, liveObj, stellar);

			int fillCol = selected ? 0xEE162A48 : (hovered ? 0xCC112038 : (isLiveActive ? 0xAA161D2B : 0x660B1220));
			int barCol = isLiveActive ? COL_GOLD
				: (actStatus == MissionProgress.ActStatus.COMPLETED ? COL_GREEN
				: (selected ? COL_CYAN : 0xFF1F304A));
			int outlineCol = selected ? (isLiveActive ? COL_GOLD : COL_CYAN)
				: (hovered ? 0xFF2F5580 : (isLiveActive ? 0x77FACC15 : 0x441B2D48));

			g.fill(nx, ny, nx + navItemW, ny + nh, fillCol);
			g.renderOutline(nx, ny, navItemW, nh, outlineCol);
			g.fill(nx, ny, nx + 3, ny + nh, barCol);

			drawScaledIcon(g, nx + 6, ny + 5, new ItemStack(tabIcon(i)), 0.75f);

			String rawLabel = Component.translatable("codex.galacticpurpose.tab." + i).getString();
			String clippedLabel = this.font.plainSubstrByWidth(rawLabel, navItemW - 34);
			int txtCol = selected ? COL_TEXT_PRIMARY
				: (isLiveActive ? COL_GOLD
				: (actStatus == MissionProgress.ActStatus.COMPLETED ? 0xFF86EFAC : COL_TEXT_SECONDARY));
			g.drawString(this.font, clippedLabel, nx + 21, ny + 7, txtCol, false);

			if (actStatus == MissionProgress.ActStatus.COMPLETED) {
				g.drawString(this.font, "✓", nx + navItemW - 10, ny + 7, COL_GREEN, false);
			} else if (isLiveActive) {
				g.drawString(this.font, "●", nx + navItemW - 10, ny + 7, COL_GOLD, false);
			}

			this.clickZones.add(new ClickZone(nx, ny, navItemW, nh, () -> selectChapter(chapterIdx), null));
		}

		// 4. Right Content Area: Sticky Live Mission Directive Banner + Chapter Body + Micro-Footer
		int cx = railX + railW + 7;
		int cw = w - railW - 14;
		int bannerY = y + 29;
		renderLiveDirectiveBanner(g, cx, bannerY, cw, liveObj);

		int bodyY = bannerY + 28;
		int bodyH = h - (bodyY - y) - 16;

		switch (this.selectedChapter) {
			case 0 -> renderOverviewChapter(g, cx, bodyY, cw, mouseX, mouseY, flags, liveObj, stellar);
			case 1 -> renderEarthCollapseChapter(g, cx, bodyY, cw);
			case 2 -> renderMarsEnergyChapter(g, cx, bodyY, cw);
			case 3 -> renderRedGiantChapter(g, cx, bodyY, cw);
			case 4 -> renderWormholeChapter(g, cx, bodyY, cw, bodyH, mouseX, mouseY);
			case 5 -> renderErebusExoplanetsChapter(g, cx, bodyY, cw, flags);
			case 6 -> renderAetherAndBossesChapter(g, cx, bodyY, cw);
			case 7 -> renderStellarRebirthChapter(g, cx, bodyY, cw);
			case 8 -> renderRecipesAndArmorChapter(g, cx, bodyY, cw, mouseX, mouseY);
		}

		// Micro-footer keyboard & click tip
		String footer = Component.translatable("codex.galacticpurpose.footer_keys").getString();
		g.drawString(this.font, this.font.plainSubstrByWidth(footer, cw), cx, y + h - 11, 0xFF64748B, false);

		// 5. Render Rich Hover Tooltips (Items with "Click for recipe" hint, or clickable zones)
		for (HoverItem hi : this.hoverItems) {
			if (mouseX >= hi.x() && mouseX <= hi.x() + hi.size() && mouseY >= hi.y() && mouseY <= hi.y() + hi.size()) {
				List<Component> lines = new ArrayList<>();
				lines.add(hi.stack().getHoverName().copy().withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
				if (hi.recipeIndex() >= 0 && this.selectedChapter != 8) {
					lines.add(Component.translatable("codex.galacticpurpose.tip.click_recipe").withStyle(ChatFormatting.GOLD));
				}
				g.renderComponentTooltip(this.font, lines, mouseX, mouseY);
				return;
			}
		}
		for (ClickZone zone : this.clickZones) {
			if (zone.hoverTip() != null && zone.contains(mouseX, mouseY)) {
				g.renderTooltip(this.font, zone.hoverTip(), mouseX, mouseY);
				return;
			}
		}
	}

	private MissionProgress.ActStatus actStatusForChapter(int chapter, int flags, MissionProgress.Objective liveObj, StellarStage stellar) {
		if (chapter >= 1 && chapter <= 5) {
			return MissionProgress.evaluateActStatus(chapter - 1, flags, liveObj, stellar);
		}
		if (chapter == 6) {
			boolean colossusDone = MissionProgress.has(flags, MissionProgress.BIT_BOSS_COLOSSUS) || stellar != StellarStage.DYING_RED_GIANT;
			if (colossusDone) return MissionProgress.ActStatus.COMPLETED;
			return liveObj.actNumber() == 6 ? MissionProgress.ActStatus.ACTIVE : MissionProgress.ActStatus.UPCOMING;
		}
		if (chapter == 7) {
			return MissionProgress.evaluateActStatus(5, flags, liveObj, stellar);
		}
		return MissionProgress.ActStatus.UPCOMING;
	}

	private void renderLiveDirectiveBanner(GuiGraphics g, int x, int y, int w, MissionProgress.Objective liveObj) {
		g.fill(x, y, x + w, y + 24, 0xDD0D1E34);
		g.renderOutline(x, y, w, 24, 0xAA2A4D7A);
		g.fill(x, y, x + 3, y + 24, COL_GOLD);

		String actTag = Component.translatable("hud.galacticpurpose.objective_act_header", liveObj.actNumber()).getString();
		g.drawString(this.font, this.font.plainSubstrByWidth(actTag, w - 12), x + 7, y + 3, COL_GOLD, false);
		String objTxt = "▶ " + ClientProgressionState.formatObjectiveComponent(liveObj).getString();
		g.drawString(this.font, this.font.plainSubstrByWidth(objTxt, w - 12), x + 7, y + 13, COL_TEXT_PRIMARY, false);
	}

	private void renderOverviewChapter(
		GuiGraphics g, int x, int y, int w, int mouseX, int mouseY,
		int flags, MissionProgress.Objective liveObj, StellarStage stellar
	) {
		Item[] stageIcons = {
			ModBlocks.SOLAR_TELEMETRY_MONITOR.asItem(),
			ModBlocks.THERMAL_HEATER.asItem(),
			ModBlocks.MAGNETOSPHERE_TOWER.asItem(),
			ModBlocks.WORMHOLE_CORE.asItem(),
			ModItems.QUANTUM_CORE,
			ModBlocks.STELLAR_CONTROL_CONSOLE.asItem()
		};
		int[] stageColors = {COL_RED, COL_GREEN, COL_ORANGE, COL_PURPLE, COL_CYAN, COL_GOLD};
		int[] targetChapters = {1, 2, 3, 4, 5, 6};

		int rowY = y;
		for (int i = 0; i < 6; i++) {
			final int destChapter = (i == 5 && (MissionProgress.has(flags, MissionProgress.BIT_BOSS_COLOSSUS) || stellar != StellarStage.DYING_RED_GIANT))
				? 7 : targetChapters[i];
			MissionProgress.ActStatus status = MissionProgress.evaluateActStatus(i, flags, liveObj, stellar);
			boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= rowY && mouseY <= rowY + 29;

			int bgColor = switch (status) {
				case COMPLETED -> hovered ? 0xCC123326 : 0x990D241B;
				case ACTIVE -> hovered ? 0xDD1C3354 : 0xBB142742;
				case UPCOMING -> hovered ? 0xCC162238 : 0x880E1626;
			};
			int barColor = status == MissionProgress.ActStatus.COMPLETED ? COL_GREEN
				: (status == MissionProgress.ActStatus.ACTIVE ? COL_GOLD : stageColors[i]);
			int borderCol = hovered ? COL_CYAN
				: (status == MissionProgress.ActStatus.ACTIVE ? 0xBBFACC15 : 0x55223654);

			g.fill(x, rowY, x + w, rowY + 29, bgColor);
			g.renderOutline(x, rowY, w, 29, borderCol);
			g.fill(x, rowY, x + 3, rowY + 29, barColor);
			drawIcon(g, x + 6, rowY + 6, new ItemStack(stageIcons[i]));

			String badgeKey = switch (status) {
				case COMPLETED -> "codex.galacticpurpose.badge.done";
				case ACTIVE -> "codex.galacticpurpose.badge.active";
				case UPCOMING -> "codex.galacticpurpose.badge.next";
			};
			String badgeTxt = Component.translatable(badgeKey).getString();
			int bw = this.font.width(badgeTxt) + 8;
			int bx = x + w - bw - 5;
			int badgeBg = status == MissionProgress.ActStatus.COMPLETED ? 0xAA14532D
				: (status == MissionProgress.ActStatus.ACTIVE ? 0xAA713F12 : 0x881E293B);
			g.fill(bx, rowY + 3, bx + bw, rowY + 13, badgeBg);
			g.drawString(this.font, badgeTxt, bx + 4, rowY + 4, barColor, false);

			String titleText = Component.translatable("codex.galacticpurpose.ch0.s" + (i + 1) + ".t").getString();
			g.drawString(this.font, this.font.plainSubstrByWidth(titleText, w - bw - 38), x + 26, rowY + 3, barColor, false);
			int descColor = status == MissionProgress.ActStatus.COMPLETED ? 0xFFBBF7D0
				: (status == MissionProgress.ActStatus.ACTIVE ? COL_TEXT_PRIMARY : COL_TEXT_MUTED);
			drawWrappedCompact(g, x + 26, rowY + 14, w - 32, "codex.galacticpurpose.ch0.s" + (i + 1) + ".d", descColor, 1, 9);

			this.clickZones.add(new ClickZone(
				x, rowY, w, 29,
				() -> selectChapter(destChapter),
				Component.translatable("codex.galacticpurpose.tip.click_chapter").withStyle(ChatFormatting.AQUA)
			));
			rowY += 32;
		}
	}

	private void renderEarthCollapseChapter(GuiGraphics g, int x, int y, int w) {
		drawHeaderWithStatus(g, x, y, w, "codex.galacticpurpose.ch1.title", COL_RED,
			Component.translatable("codex.galacticpurpose.ch1.live_day",
				ClientClimateState.getDay(),
				Component.translatable(ClientClimateState.getPhase().translationKey())).getString(),
			COL_GOLD);

		int yy = drawWrappedCompact(g, x, y + 14, w, "codex.galacticpurpose.ch1.body", COL_TEXT_SECONDARY, 3, 9);

		String[] phases = {"p1", "p2", "p3", "p4"};
		int[] colors = {COL_GREEN, COL_GOLD, COL_ORANGE, COL_RED};
		int py = yy + 4;
		for (int i = 0; i < 4; i++) {
			boolean cur = ClientClimateState.isActiveInDimension() && ClientClimateState.getPhase().ordinal() == i;
			g.fill(x, py, x + w, py + 21, cur ? 0xCC1E2C47 : COL_BG_CARD);
			if (cur) {
				g.renderOutline(x, py, w, 21, colors[i]);
			}
			g.fill(x, py, x + 3, py + 21, colors[i]);
			drawWrappedCompact(g, x + 7, py + 2, w - 10, "codex.galacticpurpose.ch1." + phases[i], colors[i], 2, 9);
			py += 24;
		}

		int gy = py + 4;
		drawClipped(g, x, gy, w, "codex.galacticpurpose.ch1.gear", COL_GOLD);
		drawIconRow(g, x, gy + 11,
			ModBlocks.LEAD_CONCRETE.asItem(), ModBlocks.SOLAR_FLUX_GENERATOR.asItem(),
			ModBlocks.FLUX_CABLE.asItem(), ModItems.THERMAL_CHESTPLATE,
			ModBlocks.STARSHIP_WORKBENCH.asItem(), ModItems.STARSHIP_FUEL_CELL);
	}

	private void renderMarsEnergyChapter(GuiGraphics g, int x, int y, int w) {
		MarsProgressSnapshot snap = ClientMarsState.snapshot();
		int towers = MarsMagnetosphereRules.activeTowerCount(ClientMarsState.getMagnetosphereMask());
		drawHeaderWithStatus(g, x, y, w, "codex.galacticpurpose.ch2.title", COL_GREEN,
			Component.translatable("codex.galacticpurpose.ch2.live_stats",
				Math.round(snap.heatPercent()), Math.round(snap.pressurePercent()),
				Math.round(snap.oxygenPercent()), towers).getString(),
			COL_CYAN);

		int yy = drawWrappedCompact(g, x, y + 14, w, "codex.galacticpurpose.ch2.body", COL_TEXT_SECONDARY, 3, 9);

		drawIconRow(g, x, yy + 3,
			ModBlocks.THERMAL_HEATER.asItem(), ModBlocks.PRESSURE_DRILL.asItem(),
			ModBlocks.FLORA_OXYGENATOR.asItem(), ModBlocks.ATMOSPHERE_CONDENSER.asItem(),
			ModBlocks.SOLAR_FLUX_GENERATOR.asItem(), ModBlocks.FLUX_CABLE.asItem(),
			ModItems.LEAD_ENERGY_CELL);

		int ty = yy + 25;
		g.fill(x, ty, x + w, ty + 46, COL_BG_CARD);
		g.renderOutline(x, ty, w, 46, 0x8822C55E);
		g.fill(x, ty, x + 3, ty + 46, COL_GREEN);
		drawClipped(g, x + 7, ty + 5, w - 12, "codex.galacticpurpose.ch2.ti1", COL_CYAN);
		drawClipped(g, x + 7, ty + 18, w - 12, "codex.galacticpurpose.ch2.ti2", 0xFF4ADE80);
		drawClipped(g, x + 7, ty + 31, w - 12, "codex.galacticpurpose.ch2.ti3", COL_GOLD);

		int ey = ty + 51;
		g.fill(x, ey, x + w, ey + 56, COL_BG_CARD_ALT);
		g.renderOutline(x, ey, w, 56, 0x8838BDF8);
		g.fill(x, ey, x + 3, ey + 56, COL_CYAN);
		drawClipped(g, x + 7, ey + 5, w - 12, "codex.galacticpurpose.ch2.compat_title", COL_CYAN);
		drawWrappedCompact(g, x + 7, ey + 17, w - 12, "codex.galacticpurpose.ch2.compat_body", COL_TEXT_SECONDARY, 4, 9);
	}

	private void renderRedGiantChapter(GuiGraphics g, int x, int y, int w) {
		drawHeader(g, x, y, "codex.galacticpurpose.ch3.title", COL_ORANGE);
		int yy = drawWrappedCompact(g, x, y + 12, w, "codex.galacticpurpose.ch3.body", COL_TEXT_SECONDARY, 3, 9);

		int fy = yy + 4;
		g.fill(x, fy, x + w, fy + 36, COL_BG_CARD);
		g.renderOutline(x, fy, w, 36, COL_BORDER);
		drawClipped(g, x + 6, fy + 3, w - 12, "codex.galacticpurpose.ch3.chain", COL_GOLD);
		drawIcon(g, x + 6, fy + 15, new ItemStack(ModBlocks.MARS_BIO_BLOOM));
		g.drawString(this.font, "→", x + 26, fy + 19, COL_CYAN, false);
		drawIcon(g, x + 38, fy + 15, new ItemStack(ModItems.MARS_BIO_ESSENCE, 2));
		g.drawString(this.font, "→", x + 58, fy + 19, COL_CYAN, false);
		drawIcon(g, x + 70, fy + 15, new ItemStack(ModBlocks.BIO_DISTILLER));
		g.drawString(this.font, "→", x + 90, fy + 19, COL_CYAN, false);
		drawIcon(g, x + 102, fy + 15, new ItemStack(ModItems.EXOTIC_BIO_FUEL));
		g.drawString(this.font, "+", x + 124, fy + 19, COL_GOLD, false);
		drawIcon(g, x + 136, fy + 15, new ItemStack(ModBlocks.DEEP_SPACE_TELESCOPE));
		g.drawString(this.font, "→", x + 156, fy + 19, COL_CYAN, false);
		drawIcon(g, x + 168, fy + 15, new ItemStack(ModItems.forCoordinateCard(ExoplanetRoute.HEPHAESTUS_IV)));

		int by = fy + 41;
		g.fill(x, by, x + w, by + 90, COL_BG_CARD_ALT);
		g.renderOutline(x, by, w, 90, 0xAAEA580C);
		g.fill(x, by, x + 3, by + 90, COL_ORANGE);
		drawClipped(g, x + 7, by + 5, w - 12, "codex.galacticpurpose.ch3.storm_title", COL_ORANGE);
		drawWrappedCompact(g, x + 7, by + 16, w - 12, "codex.galacticpurpose.ch3.storm_body", COL_TEXT_SECONDARY, 5, 9);
		drawIconRow(g, x + 7, by + 65,
			ModBlocks.MAGNETOSPHERE_TOWER.asItem(), ModBlocks.SOLAR_TELEMETRY_MONITOR.asItem(),
			ModBlocks.LEAD_CONCRETE.asItem(), ModBlocks.LEADED_GLASS.asItem(),
			ModBlocks.LEADED_DOOR.asItem(), ModItems.LEAD_CHESTPLATE);
	}

	private void renderWormholeChapter(GuiGraphics g, int x, int y, int w, int bodyH, int mouseX, int mouseY) {
		drawHeader(g, x, y, "codex.galacticpurpose.ch4.title", COL_PURPLE);

		int cardW = (w - 6) / 2;
		int cy = y + 12;
		g.fill(x, cy, x + cardW, cy + 78, COL_BG_CARD);
		g.renderOutline(x, cy, cardW, 78, 0xAA38BDF8);
		g.fill(x, cy, x + 2, cy + 78, COL_CYAN);
		drawClipped(g, x + 6, cy + 4, cardW - 10, "codex.galacticpurpose.ch4.t1_title", COL_CYAN);
		drawWrappedCompact(g, x + 6, cy + 15, cardW - 10, "codex.galacticpurpose.ch4.t1_body", COL_TEXT_SECONDARY, 6, 9);

		int rx = x + cardW + 6;
		g.fill(rx, cy, rx + cardW, cy + 78, COL_BG_CARD);
		g.renderOutline(rx, cy, cardW, 78, 0xAAFACC15);
		g.fill(rx, cy, rx + 2, cy + 78, COL_GOLD);
		drawClipped(g, rx + 6, cy + 4, cardW - 10, "codex.galacticpurpose.ch4.t2_title", COL_GOLD);
		drawWrappedCompact(g, rx + 6, cy + 15, cardW - 10, "codex.galacticpurpose.ch4.t2_body", COL_TEXT_SECONDARY, 6, 9);

		int ly = cy + 82;
		drawIconRow(g, x, ly,
			ModBlocks.WORMHOLE_CORE.asItem(), ModBlocks.WORMHOLE_STABILIZER_PYLON.asItem(),
			ModBlocks.WORMHOLE_INJECTOR.asItem(), ModItems.WORMHOLE_CARGO_DRONE,
			ModItems.STRUCTURE_ASSEMBLER, ModItems.CRYO_COOLANT_CANISTER,
			ModBlocks.SUPERCONDUCTOR_CABLE.asItem());

		int wy = ly + 22;
		g.fill(x, wy, x + w, wy + 48, 0xAA2A0E14);
		g.renderOutline(x, wy, w, 48, 0xCCEF4444);
		g.fill(x, wy, x + 3, wy + 48, COL_RED);
		drawClipped(g, x + 7, wy + 4, w - 12, "codex.galacticpurpose.ch4.warn_title", COL_RED);
		drawWrappedCompact(g, x + 7, wy + 15, w - 12, "codex.galacticpurpose.ch4.warn_body", 0xFFFECACA, 3, 9);

		// Custom Sleek FUI Hologram Action Bar (zero ugly vanilla gray buttons!)
		int btnY = y + bodyH - 18;
		int b1w = (w - 8) / 3;
		int b2w = b1w + 10;
		int b3w = w - b1w - b2w - 8;
		drawFuiPillButton(g, x, btnY, b1w, 17,
			Component.translatable("codex.galacticpurpose.btn.holo_personal"), COL_CYAN, 0xFF0E233A, mouseX, mouseY,
			() -> {
				WormholeHologramRenderer.projectInFrontOfPlayer(WormholeTier.PERSONAL);
				this.onClose();
			}, null);
		drawFuiPillButton(g, x + b1w + 4, btnY, b2w, 17,
			Component.translatable("codex.galacticpurpose.btn.holo_colossal"), COL_GOLD, 0xFF28200B, mouseX, mouseY,
			() -> {
				WormholeHologramRenderer.projectInFrontOfPlayer(WormholeTier.COLOSSAL);
				this.onClose();
			}, null);
		drawFuiPillButton(g, x + b1w + b2w + 8, btnY, b3w, 17,
			Component.translatable("codex.galacticpurpose.btn.holo_clear"), COL_RED, 0xFF2B1118, mouseX, mouseY,
			() -> {
				WormholeHologramRenderer.clear();
				this.onClose();
			}, null);
	}

	private void renderErebusExoplanetsChapter(GuiGraphics g, int x, int y, int w, int flags) {
		int defeated = MissionProgress.guardianDefeatCount(flags);
		boolean sanctuaryOpen = MissionProgress.has(flags, MissionProgress.BIT_QUANTUM_CORE)
			|| MissionProgress.has(flags, MissionProgress.BIT_SANCTUARY_VISITED);
		drawHeaderWithStatus(g, x, y, w, "codex.galacticpurpose.ch5.title", COL_GOLD,
			Component.translatable("codex.galacticpurpose.ch5.live_relics", defeated,
				Component.translatable(sanctuaryOpen ? "codex.galacticpurpose.state.unlocked" : "codex.galacticpurpose.state.locked")).getString(),
			sanctuaryOpen ? COL_GREEN : COL_CYAN);

		int yy = drawWrappedCompact(g, x, y + 13, w, "codex.galacticpurpose.ch5.intro", COL_TEXT_SECONDARY, 2, 9);

		Item[] planetLoot = {ModItems.FUSION_CORE, ModItems.BIO_STABILIZER, ModItems.SINGULARITY_LENS, ModItems.STELLAR_SINGULARITY_MATRIX};
		Item[] planetSuit = {ModItems.THERMAL_CHESTPLATE, ModItems.PRESSURE_CHESTPLATE, ModItems.THERMAL_CHESTPLATE, ModBlocks.BOSS_ALTAR.asItem()};
		int[] colors = {COL_ORANGE, 0xFF0EA5E9, COL_PURPLE, COL_GREEN};
		boolean[] done = {
			MissionProgress.has(flags, MissionProgress.BIT_BOSS_IGNIS),
			MissionProgress.has(flags, MissionProgress.BIT_BOSS_CHARYBDIS),
			MissionProgress.has(flags, MissionProgress.BIT_BOSS_ORPHEUS),
			MissionProgress.has(flags, MissionProgress.BIT_BOSS_COLOSSUS)
		};

		int ry = yy + 4;
		for (int i = 0; i < 4; i++) {
			g.fill(x, ry, x + w, ry + 36, done[i] ? 0x990D241B : COL_BG_CARD);
			g.renderOutline(x, ry, w, 36, done[i] ? 0x8822C55E : 0x55223654);
			g.fill(x, ry, x + 3, ry + 36, done[i] ? COL_GREEN : colors[i]);
			drawIcon(g, x + 6, ry + 9, new ItemStack(planetSuit[i]));
			drawIcon(g, x + w - 22, ry + 9, new ItemStack(planetLoot[i]));
			String pTitle = (done[i] ? "✓ " : "") + Component.translatable("codex.galacticpurpose.ch5.p" + (i + 1) + ".t").getString();
			g.drawString(this.font, this.font.plainSubstrByWidth(pTitle, w - 54), x + 26, ry + 3, done[i] ? COL_GREEN : colors[i], false);
			drawWrappedCompact(g, x + 26, ry + 13, w - 54, "codex.galacticpurpose.ch5.p" + (i + 1) + ".d", COL_TEXT_SECONDARY, 2, 9);
			ry += 39;
		}
	}

	private void renderAetherAndBossesChapter(GuiGraphics g, int x, int y, int w) {
		drawHeader(g, x, y, "codex.galacticpurpose.ch7.title", COL_CYAN);
		int yy = drawWrappedCompact(g, x, y + 12, w, "codex.galacticpurpose.ch7.intro", COL_TEXT_SECONDARY, 3, 9);

		int r1 = yy + 4;
		g.fill(x, r1, x + w, r1 + 66, COL_BG_CARD);
		g.renderOutline(x, r1, w, 66, 0x8838BDF8);
		g.fill(x, r1, x + 3, r1 + 66, COL_CYAN);
		drawClipped(g, x + 7, r1 + 4, w - 12, "codex.galacticpurpose.ch7.reactor_title", COL_CYAN);
		drawWrappedCompact(g, x + 7, r1 + 15, w - 12, "codex.galacticpurpose.ch7.reactor_body", COL_TEXT_SECONDARY, 3, 9);
		drawIconRow(g, x + 7, r1 + 44,
			ModBlocks.AETHER_REACTOR_CORE.asItem(), ModBlocks.AETHER_REACTOR_COIL.asItem(),
			ModBlocks.AETHER_REACTOR_PORT.asItem(), ModItems.AETHERIUM_CRYSTAL,
			ModItems.CRYO_COOLANT_CANISTER, ModItems.ARK_ENERGY_CELL);

		int r2 = r1 + 71;
		g.fill(x, r2, x + w, r2 + 78, 0xAA21131B);
		g.renderOutline(x, r2, w, 78, 0xAAFACC15);
		g.fill(x, r2, x + 3, r2 + 78, COL_GOLD);
		drawClipped(g, x + 7, r2 + 4, w - 12, "codex.galacticpurpose.ch7.boss_title", COL_GOLD);
		drawWrappedCompact(g, x + 7, r2 + 15, w - 12, "codex.galacticpurpose.ch7.boss_body", COL_TEXT_PRIMARY, 4, 9);
		drawIconRow(g, x + 7, r2 + 55,
			ModBlocks.BOSS_ALTAR.asItem(), ModItems.IGNIS_THERMAL_BLADE,
			ModItems.ABYSSAL_HARPOON, ModItems.SINGULARITY_LENS, ModItems.STELLAR_SINGULARITY_MATRIX);
	}

	private void renderStellarRebirthChapter(GuiGraphics g, int x, int y, int w) {
		drawHeader(g, x, y, "codex.galacticpurpose.ch8.title", COL_GOLD);
		int yy = drawWrappedCompact(g, x, y + 12, w, "codex.galacticpurpose.ch8.intro", COL_TEXT_SECONDARY, 3, 9);

		Item[] icons = {
			ModItems.STELLAR_SINGULARITY_MATRIX,
			ModItems.SINGULARITY_DESTABILIZER_COIL,
			ModItems.PROTOSTAR_IGNITION_SEED,
			ModBlocks.ARK_BIOSPHERE_CORE.asItem()
		};
		int[] colors = {COL_GOLD, COL_RED, COL_CYAN, COL_GREEN};
		int sy = yy + 4;
		for (int i = 0; i < 4; i++) {
			g.fill(x, sy, x + w, sy + 34, COL_BG_CARD);
			g.renderOutline(x, sy, w, 34, 0x55223654);
			g.fill(x, sy, x + 3, sy + 34, colors[i]);
			drawIcon(g, x + 6, sy + 8, new ItemStack(icons[i]));
			drawClipped(g, x + 26, sy + 3, w - 30, "codex.galacticpurpose.ch8.s" + (i + 1) + ".t", colors[i]);
			drawWrappedCompact(g, x + 26, sy + 13, w - 30, "codex.galacticpurpose.ch8.s" + (i + 1) + ".d", COL_TEXT_SECONDARY, 2, 9);
			sy += 37;
		}
	}

	private void renderRecipesAndArmorChapter(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY) {
		List<VisualRecipe> list = getRecipes();
		this.selectedRecipe = Math.floorMod(this.selectedRecipe, list.size());
		VisualRecipe rec = list.get(this.selectedRecipe);

		// Top Recipe Preview Card (86px tall)
		g.fill(x, y, x + w, y + 86, COL_BG_CARD);
		g.renderOutline(x, y, w, 86, 0x8838BDF8);
		g.fill(x, y, x + 3, y + 86, COL_CYAN);

		String recHeader = (this.selectedRecipe + 1) + "/" + list.size() + " · " + Component.translatable(rec.titleKey()).getString();
		g.drawString(this.font, this.font.plainSubstrByWidth(recHeader, w - 58), x + 8, y + 5, COL_GOLD, true);

		// Compact custom < and > buttons top-right of preview card
		drawFuiPillButton(g, x + w - 44, y + 3, 18, 13, Component.literal("<"), COL_CYAN, 0xFF102038, mouseX, mouseY, () -> {
			this.selectedRecipe = (this.selectedRecipe - 1 + list.size()) % list.size();
			playClickSound();
		}, null);
		drawFuiPillButton(g, x + w - 23, y + 3, 18, 13, Component.literal(">"), COL_CYAN, 0xFF102038, mouseX, mouseY, () -> {
			this.selectedRecipe = (this.selectedRecipe + 1) % list.size();
			playClickSound();
		}, null);

		int gx = x + 10;
		int gy = y + 20;
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				int sx = gx + col * 20;
				int sy = gy + row * 20;
				g.fill(sx, sy, sx + 18, sy + 18, COL_BG_SLOT);
				g.renderOutline(sx, sy, 18, 18, 0xFF334E73);
				Item it = rec.grid9()[row * 3 + col];
				if (it != Items.AIR) {
					drawIcon(g, sx + 1, sy + 1, new ItemStack(it));
				}
			}
		}

		g.drawString(this.font, "══▶", gx + 68, gy + 24, COL_GOLD, true);
		int outX = gx + 100;
		int outY = gy + 17;
		g.fill(outX, outY, outX + 24, outY + 24, 0xFF1B273F);
		g.renderOutline(outX, outY, 24, 24, COL_GOLD);
		drawIcon(g, outX + 4, outY + 4, new ItemStack(rec.result(), rec.resultCount()));
		if (rec.resultCount() > 1) {
			g.drawString(this.font, "×" + rec.resultCount(), outX + 28, outY + 8, COL_TEXT_PRIMARY, true);
		}

		// Right-side NASA Workbench note badge inside preview card
		int noteX = outX + 48;
		int noteW = x + w - noteX - 6;
		if (noteW >= 72) {
			g.fill(noteX, gy + 2, noteX + noteW, gy + 56, 0x880B1424);
			g.renderOutline(noteX, gy + 2, noteW, 56, 0x66FACC15);
			drawIcon(g, noteX + 4, gy + 6, new ItemStack(ModBlocks.STARSHIP_WORKBENCH));
			drawWrappedCompact(g, noteX + 24, gy + 5, noteW - 27, "codex.galacticpurpose.workbench_note", 0xFFFDE68A, 5, 9);
		}

		// Middle Visual Quick-Pick Grid (ALL 30 recipes clickable in 2 crisp rows!)
		int pickY = y + 90;
		drawClipped(g, x, pickY, w, "codex.galacticpurpose.recipes_grid_title", COL_CYAN);
		int gridY = pickY + 10;
		int cols = Math.max(10, Math.min(15, w / 20));
		for (int i = 0; i < list.size(); i++) {
			final int idx = i;
			int col = i % cols;
			int row = i / cols;
			int tx = x + col * 20;
			int ty = gridY + row * 20;
			boolean isSel = (i == this.selectedRecipe);
			boolean isHov = mouseX >= tx && mouseX <= tx + 18 && mouseY >= ty && mouseY <= ty + 18;
			g.fill(tx, ty, tx + 18, ty + 18, isSel ? 0xFF23385C : (isHov ? 0xFF1A2C4A : COL_BG_SLOT));
			g.renderOutline(tx, ty, 18, 18, isSel ? COL_GOLD : (isHov ? COL_CYAN : 0xFF243754));
			drawIconNoLink(g, tx + 1, ty + 1, new ItemStack(list.get(i).result()));
			this.clickZones.add(new ClickZone(tx, ty, 18, 18, () -> {
				this.selectedRecipe = idx;
				playClickSound();
			}, null));
		}

		// Bottom Compact 3-Column Situational Suit Guide
		int ay = gridY + ((list.size() + cols - 1) / cols) * 20 + 4;
		int suitCardW = (w - 6) / 3;
		Item[] suits = {ModItems.LEAD_CHESTPLATE, ModItems.THERMAL_CHESTPLATE, ModItems.PRESSURE_CHESTPLATE};
		String[] suitKeys = {"codex.galacticpurpose.ch6.a1", "codex.galacticpurpose.ch6.a2", "codex.galacticpurpose.ch6.a3"};
		int[] suitCols = {COL_TEXT_PRIMARY, 0xFFFDBA74, 0xFF7DD3FC};
		for (int i = 0; i < 3; i++) {
			int sx = x + i * (suitCardW + 3);
			g.fill(sx, ay, sx + suitCardW, ay + 36, COL_BG_CARD);
			g.renderOutline(sx, ay, suitCardW, 36, 0x662A446B);
			drawIcon(g, sx + 4, ay + 9, new ItemStack(suits[i]));
			drawWrappedCompact(g, sx + 23, ay + 4, suitCardW - 26, suitKeys[i], suitCols[i], 3, 9);
		}
	}

	private void drawCornerBrackets(GuiGraphics g, int x, int y, int w, int h, int color) {
		int len = 7;
		// Top-left
		g.fill(x, y, x + len, y + 1, color);
		g.fill(x, y, x + 1, y + len, color);
		// Top-right
		g.fill(x + w - len, y, x + w, y + 1, color);
		g.fill(x + w - 1, y, x + w, y + len, color);
		// Bottom-left
		g.fill(x, y + h - 1, x + len, y + h, color);
		g.fill(x, y + h - len, x + 1, y + h, color);
		// Bottom-right
		g.fill(x + w - len, y + h - 1, x + w, y + h, color);
		g.fill(x + w - 1, y + h - len, x + w, y + h, color);
	}

	private void drawFuiPillButton(
		GuiGraphics g, int bx, int by, int bw, int bh, Component label,
		int accentCol, int bgBase, int mouseX, int mouseY, Runnable onClick, Component tip
	) {
		boolean hovered = mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + bh;
		int fill = hovered ? ((0xFF << 24) | (bgBase & 0x00FFFFFF) + 0x0A121C) : bgBase;
		g.fill(bx, by, bx + bw, by + bh, hovered ? 0xEE1B3252 : fill);
		g.renderOutline(bx, by, bw, bh, hovered ? 0xFFFFFFFF : accentCol);
		String txt = this.font.plainSubstrByWidth(label.getString(), bw - 6);
		g.drawCenteredString(this.font, txt, bx + bw / 2, by + (bh - 8) / 2, hovered ? 0xFFFFFFFF : accentCol);
		this.clickZones.add(new ClickZone(bx, by, bw, bh, onClick, tip));
	}

	private void drawHeader(GuiGraphics g, int x, int y, String key, int color) {
		g.drawString(this.font, Component.translatable(key), x, y, color, true);
	}

	private void drawHeaderWithStatus(GuiGraphics g, int x, int y, int w, String titleKey, int titleCol, String statusText, int statusCol) {
		String titleStr = Component.translatable(titleKey).getString();
		int sw = this.font.width(statusText) + 8;
		int maxTitleW = Math.max(60, w - sw - 6);
		g.drawString(this.font, this.font.plainSubstrByWidth(titleStr, maxTitleW), x, y, titleCol, true);
		int sx = x + w - sw;
		g.fill(sx, y - 1, sx + sw, y + 10, 0xAA0F223B);
		g.renderOutline(sx, y - 1, sw, 11, 0x6638BDF8);
		g.drawString(this.font, statusText, sx + 4, y + 1, statusCol, false);
	}

	private void drawClipped(GuiGraphics g, int x, int y, int maxWidth, String key, int color) {
		String raw = Component.translatable(key).getString();
		String clipped = this.font.plainSubstrByWidth(raw, maxWidth);
		g.drawString(this.font, clipped, x, y, color, false);
	}

	private int drawWrappedCompact(GuiGraphics g, int x, int y, int width, String key, int color, int maxLines, int lineHeight) {
		List<FormattedCharSequence> lines = this.font.split(Component.translatable(key), width);
		int curY = y;
		int count = Math.min(lines.size(), maxLines);
		for (int i = 0; i < count; i++) {
			g.drawString(this.font, lines.get(i), x, curY, color, false);
			curY += lineHeight;
		}
		return curY;
	}

	private void drawIconRow(GuiGraphics g, int x, int y, Item... items) {
		for (int i = 0; i < items.length; i++) {
			int ix = x + i * 22;
			int recIdx = findRecipeIndex(items[i]);
			g.fill(ix - 1, y - 1, ix + 17, y + 17, COL_BG_SLOT);
			g.renderOutline(ix - 1, y - 1, 18, 18, recIdx >= 0 ? 0xFF33557F : COL_BORDER);
			drawIcon(g, ix, y, new ItemStack(items[i]));
		}
	}

	private void drawIcon(GuiGraphics g, int x, int y, ItemStack stack) {
		g.renderItem(stack, x, y);
		g.renderItemDecorations(this.font, stack, x, y);
		this.hoverItems.add(new HoverItem(x, y, 16, stack, findRecipeIndex(stack.getItem())));
	}

	private void drawIconNoLink(GuiGraphics g, int x, int y, ItemStack stack) {
		g.renderItem(stack, x, y);
		g.renderItemDecorations(this.font, stack, x, y);
		this.hoverItems.add(new HoverItem(x, y, 16, stack, -1));
	}

	private void drawScaledIcon(GuiGraphics g, int x, int y, ItemStack stack, float scale) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0.0f);
		g.pose().scale(scale, scale, 1.0f);
		g.renderItem(stack, 0, 0);
		g.pose().popPose();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
