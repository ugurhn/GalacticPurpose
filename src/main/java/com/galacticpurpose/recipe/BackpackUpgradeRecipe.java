package com.galacticpurpose.recipe;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.item.ExpeditionBackpackItem;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/**
 * Shaped crafting recipe wrapper for upgrading Tier 1 -> Tier 2 -> Tier 3 Expedition Backpacks
 * while preserving 100% of stored items inside DataComponents.CONTAINER!
 */
public final class BackpackUpgradeRecipe implements CraftingRecipe {
	public static final RecipeSerializer<BackpackUpgradeRecipe> SERIALIZER = Registry.register(
		BuiltInRegistries.RECIPE_SERIALIZER,
		GalacticPurpose.id("backpack_upgrade"),
		new Serializer()
	);

	private final ShapedRecipe delegate;

	public BackpackUpgradeRecipe(ShapedRecipe delegate) {
		this.delegate = delegate;
	}

	public static void register() {
		// Triggers static registration of SERIALIZER.
	}

	public ShapedRecipe delegate() {
		return this.delegate;
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return this.delegate.matches(input, level);
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
		ItemStack result = this.delegate.assemble(input, registries);
		for (int i = 0; i < input.size(); i++) {
			ItemStack candidate = input.getItem(i);
			if (candidate.getItem() instanceof ExpeditionBackpackItem) {
				ItemContainerContents contents = candidate.get(DataComponents.CONTAINER);
				if (contents != null) {
					result.set(DataComponents.CONTAINER, contents);
				}
				if (candidate.has(DataComponents.CUSTOM_NAME)) {
					result.set(DataComponents.CUSTOM_NAME, candidate.get(DataComponents.CUSTOM_NAME));
				}
				break;
			}
		}
		return result;
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return this.delegate.canCraftInDimensions(width, height);
	}

	@Override
	public ItemStack getResultItem(HolderLookup.Provider registries) {
		return this.delegate.getResultItem(registries);
	}

	@Override
	public NonNullList<Ingredient> getIngredients() {
		return this.delegate.getIngredients();
	}

	@Override
	public String getGroup() {
		return this.delegate.getGroup();
	}

	@Override
	public CraftingBookCategory category() {
		return this.delegate.category();
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return SERIALIZER;
	}

	private static final class Serializer implements RecipeSerializer<BackpackUpgradeRecipe> {
		private static final MapCodec<BackpackUpgradeRecipe> CODEC =
			RecipeSerializer.SHAPED_RECIPE.codec().xmap(BackpackUpgradeRecipe::new, BackpackUpgradeRecipe::delegate);
		private static final StreamCodec<RegistryFriendlyByteBuf, BackpackUpgradeRecipe> STREAM_CODEC =
			RecipeSerializer.SHAPED_RECIPE.streamCodec().map(BackpackUpgradeRecipe::new, BackpackUpgradeRecipe::delegate);

		@Override
		public MapCodec<BackpackUpgradeRecipe> codec() {
			return CODEC;
		}

		@Override
		public StreamCodec<RegistryFriendlyByteBuf, BackpackUpgradeRecipe> streamCodec() {
			return STREAM_CODEC;
		}
	}
}
