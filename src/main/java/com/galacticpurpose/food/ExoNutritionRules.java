package com.galacticpurpose.food;

import com.galacticpurpose.climate.CollapsePhase;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.stellar.StellarStage;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.Set;

/**
 * Pure deterministic agriculture & Nutri-Synthesizer rules.
 *
 * <p>Open-sky Earth (TERMINAL) and Mars (Red Giant) radiation, as well as hostile exoplanet skies,
 * prevent unshielded crop/sapling growth, requiring enclosed greenhouses or exoplanet rations while
 * leaving Sanctuary farms completely hospitable.
 */
public final class ExoNutritionRules {
	private ExoNutritionRules() {
	}

	/**
	 * Returns true when an exposed outdoor location is too hostile for vanilla crop/sapling growth.
	 * Sheltered roofs / greenhouses ({@code !exposedToSky}) and Sanctuary always return false.
	 */
	public static boolean isHarshCropEnvironment(
		ResourceLocation dimensionId,
		CollapsePhase earthPhase,
		boolean marsRedGiantActive,
		boolean exposedToSky
	) {
		return isHarshCropEnvironment(dimensionId, earthPhase, marsRedGiantActive, exposedToSky, StellarStage.DYING_RED_GIANT);
	}

	public static boolean isHarshCropEnvironment(
		ResourceLocation dimensionId,
		CollapsePhase earthPhase,
		boolean marsRedGiantActive,
		boolean exposedToSky,
		StellarStage stellarStage
	) {
		if (!exposedToSky || dimensionId == null) {
			return false;
		}
		StellarStage stage = stellarStage != null ? stellarStage : StellarStage.DYING_RED_GIANT;
		if (dimensionId.equals(Level.OVERWORLD.location())) {
			if (stage == StellarStage.EARTH_SELF_SUSTAINING) {
				return false;
			}
			if (stage == StellarStage.SOLAR_VOIDED_DARKNESS || stage == StellarStage.NEW_STAR_IGNITED) {
				return true;
			}
			return earthPhase == CollapsePhase.CRITICAL || earthPhase == CollapsePhase.TERMINAL;
		}
		if ("mars".equals(dimensionId.getPath())) {
			if (stage == StellarStage.SOLAR_VOIDED_DARKNESS) {
				return true;
			}
			if (stage.hasNewStar()) {
				return false;
			}
			return marsRedGiantActive;
		}
		ExoplanetRoute route = ExoplanetRoute.fromDimensionId(dimensionId);
		return route != null && route != ExoplanetRoute.SANCTUARY;
	}

	/**
	 * Order-independent recipe table supported by the Nutri-Synthesizer.
	 */
	public enum NutriRecipe {
		COMPRESSED_RATION(
			Set.of(Items.WHEAT, Items.BREAD),
			Set.of(Items.CARROT, Items.POTATO, Items.BAKED_POTATO, Items.DRIED_KELP, Items.COOKED_BEEF),
			() -> new ItemStack(ModItems.COMPRESSED_SPACE_RATION, 3)
		),
		HYDROPONIC_MARS_STEW(
			Set.of(ModItems.MARS_BIO_ESSENCE),
			Set.of(Items.CARROT, Items.POTATO, Items.BAKED_POTATO, Items.WHEAT, Items.BEETROOT, Items.MUSHROOM_STEW),
			() -> new ItemStack(ModItems.HYDROPONIC_MARS_STEW, 2)
		),
		ROASTED_EMBER_CAP(
			Set.of(ModBlocks.EMBER_CAP_MUSHROOM.asItem()),
			Set.of(ModBlocks.EMBER_ASH.asItem(), Items.COAL, Items.CHARCOAL, Items.BLAZE_POWDER),
			() -> new ItemStack(ModItems.ROASTED_EMBER_CAP, 2)
		),
		ABYSSAL_KELP_WRAP(
			Set.of(ModBlocks.LUMINESCENT_SEA_POD.asItem()),
			Set.of(Items.DRIED_KELP, Items.KELP),
			() -> new ItemStack(ModItems.ABYSSAL_KELP_WRAP, 2)
		),
		COOKED_DRIFTER_FILLET(
			Set.of(ModItems.RAW_DRIFTER_FILLET),
			Set.of(ModBlocks.LUMINESCENT_SEA_POD.asItem(), Items.DRIED_KELP, Items.COAL, Items.CHARCOAL),
			() -> new ItemStack(ModItems.COOKED_DRIFTER_FILLET, 2)
		),
		CRYO_SPORE_NECTAR(
			Set.of(ModBlocks.FROZEN_QUANTUM_SPIRE.asItem()),
			Set.of(Items.SUGAR, Items.ICE, Items.PACKED_ICE, Items.BLUE_ICE, Items.SNOWBALL),
			() -> new ItemStack(ModItems.CRYO_SPORE_NECTAR, 2)
		),
		GOLDEN_SANCTUARY_NECTAR(
			Set.of(ModItems.AETHER_FRUIT),
			Set.of(ModBlocks.SANCTUARY_BLOSSOM.asItem(), Items.HONEY_BOTTLE, Items.GOLD_NUGGET, Items.SUGAR),
			() -> new ItemStack(ModItems.GOLDEN_SANCTUARY_NECTAR, 2)
		),
		GRAZER_STEAK(
			Set.of(ModItems.RAW_GRAZER_MEAT),
			Set.of(ModItems.AETHER_FRUIT, Items.COAL, Items.CHARCOAL, ModBlocks.EMBER_ASH.asItem()),
			() -> new ItemStack(ModItems.GRAZER_STEAK, 2)
		),
		ARK_FEAST(
			Set.of(ModItems.GOLDEN_SANCTUARY_NECTAR),
			Set.of(ModItems.COOKED_DRIFTER_FILLET, ModItems.ROASTED_EMBER_CAP, ModItems.GRAZER_STEAK),
			() -> new ItemStack(ModItems.ARK_FEAST, 2)
		);

		private final Set<Item> primarySet;
		private final Set<Item> secondarySet;
		private final java.util.function.Supplier<ItemStack> outputFactory;

		NutriRecipe(
			Set<Item> primarySet,
			Set<Item> secondarySet,
			java.util.function.Supplier<ItemStack> outputFactory
		) {
			this.primarySet = primarySet;
			this.secondarySet = secondarySet;
			this.outputFactory = outputFactory;
		}

		public boolean matches(Item a, Item b) {
			if (a == null || b == null) {
				return false;
			}
			return (this.primarySet.contains(a) && this.secondarySet.contains(b))
				|| (this.primarySet.contains(b) && this.secondarySet.contains(a));
		}

		public ItemStack createOutput() {
			return this.outputFactory.get();
		}

		public static NutriRecipe findMatch(ItemStack stackA, ItemStack stackB) {
			if (stackA.isEmpty() || stackB.isEmpty()) {
				return null;
			}
			Item a = stackA.getItem();
			Item b = stackB.getItem();
			for (NutriRecipe recipe : values()) {
				if (recipe.matches(a, b)) {
					return recipe;
				}
			}
			return null;
		}
	}
}
