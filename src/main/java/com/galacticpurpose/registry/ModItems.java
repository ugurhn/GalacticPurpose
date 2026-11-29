package com.galacticpurpose.registry;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.item.ArkEnergyCellItem;
import com.galacticpurpose.item.CoordinateCardItem;
import com.galacticpurpose.item.CreativeEnergyCellItem;
import com.galacticpurpose.item.ExoFoodItem;
import com.galacticpurpose.item.ExoWeaponItem;
import com.galacticpurpose.item.ExoticBioFuelItem;
import com.galacticpurpose.item.ExpeditionLogItem;
import com.galacticpurpose.item.LeadArmorItem;
import com.galacticpurpose.item.LeadEnergyCellItem;
import com.galacticpurpose.item.MissionCodexItem;
import com.galacticpurpose.item.PressureArmorItem;
import com.galacticpurpose.item.StarshipBlueprintItem;
import com.galacticpurpose.item.StarshipFlightDirectorItem;
import com.galacticpurpose.item.StarshipFuelCellItem;
import com.galacticpurpose.item.SuitEnergyHelper;
import com.galacticpurpose.item.ThermalArmorItem;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyItem;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Registers standalone items, situational armor pieces, and item API lookups.
 */
public final class ModItems {
	public static final Item MISSION_CODEX = register("mission_codex",
		new MissionCodexItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
	public static final Item EXPEDITION_BACKPACK = register("expedition_backpack",
		new com.galacticpurpose.item.ExpeditionBackpackItem(1, 3, false, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
	public static final Item CARGO_BACKPACK = register("cargo_backpack",
		new com.galacticpurpose.item.ExpeditionBackpackItem(2, 5, true, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
	public static final Item ARK_BACKPACK = register("ark_backpack",
		new com.galacticpurpose.item.ExpeditionBackpackItem(3, 6, true, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
	public static final Item LEAD_ENERGY_CELL = register("lead_energy_cell",
		new LeadEnergyCellItem(new Item.Properties().stacksTo(1)));
	public static final Item IGNIS_ENERGY_CELL = register("ignis_energy_cell",
		new com.galacticpurpose.item.TieredEnergyCellItem(
			2_000_000L, 250_000L, "tooltip.galacticpurpose.ignis_energy_cell", ChatFormatting.GOLD, Rarity.UNCOMMON
		));
	public static final Item QUANTUM_ENERGY_CELL = register("quantum_energy_cell",
		new com.galacticpurpose.item.TieredEnergyCellItem(
			10_000_000L, 1_000_000L, "tooltip.galacticpurpose.quantum_energy_cell", ChatFormatting.LIGHT_PURPLE, Rarity.RARE
		));
	public static final Item CRYO_COOLANT_CANISTER = register("cryo_coolant_canister",
		new com.galacticpurpose.item.CryoCoolantCanisterItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
	public static final Item MARTIAN_MAGNETO_CORE = register("martian_magneto_core",
		new Item(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
	public static final Item CREATIVE_ENERGY_CELL = register("creative_energy_cell",
		new CreativeEnergyCellItem(new Item.Properties().stacksTo(1)));
	public static final Item RAW_LEAD = register("raw_lead", new Item(new Item.Properties()));
	public static final Item LEAD_INGOT = register("lead_ingot", new Item(new Item.Properties()));
	public static final Item RAW_IGNIS = register("raw_ignis", new Item(new Item.Properties()));
	public static final Item IGNIS_INGOT = register("ignis_ingot", new Item(new Item.Properties()));
	public static final Item REFINED_KEROSENE_CELL = register("refined_kerosene_cell",
		new StarshipFuelCellItem(
			new Item.Properties().stacksTo(16),
			250,
			"tooltip.galacticpurpose.refined_kerosene_cell",
			ChatFormatting.YELLOW
		));
	public static final Item STARSHIP_FUEL_CELL = register("starship_fuel_cell",
		new StarshipFuelCellItem(
			new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
			1000,
			"tooltip.galacticpurpose.starship_fuel_cell",
			ChatFormatting.GOLD
		));
	public static final Item PLASMA_FUEL_CELL = register("plasma_fuel_cell",
		new StarshipFuelCellItem(
			new Item.Properties().stacksTo(16).rarity(Rarity.RARE),
			2000,
			"tooltip.galacticpurpose.plasma_fuel_cell",
			ChatFormatting.AQUA
		));
	public static final Item AETHER_FUEL_CELL = register("aether_fuel_cell",
		new StarshipFuelCellItem(
			new Item.Properties().stacksTo(16).rarity(Rarity.EPIC),
			4000,
			"tooltip.galacticpurpose.aether_fuel_cell",
			ChatFormatting.LIGHT_PURPLE
		));
	public static final Item STARSHIP_BLUEPRINT = register("starship_blueprint",
		new StarshipBlueprintItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
	public static final Item FLIGHT_DIRECTOR = register("flight_director",
		new StarshipFlightDirectorItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
	public static final Item STRUCTURE_ASSEMBLER = register("structure_assembler",
		new com.galacticpurpose.item.StructureAssemblerItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
	public static final Item WORMHOLE_CARGO_DRONE = register("wormhole_cargo_drone",
		new com.galacticpurpose.item.WormholeDroneItem(new Item.Properties().stacksTo(4).rarity(Rarity.RARE)));
	public static final Item MARS_BIO_ESSENCE = register("mars_bio_essence", new Item(new Item.Properties()));
	public static final Item EXOTIC_BIO_FUEL = register("exotic_bio_fuel",
		new ExoticBioFuelItem(new Item.Properties()));
	public static final Item THERMIUM_CRYSTAL = register("thermium_crystal", new Item(new Item.Properties()));
	public static final Item FUSION_CORE = register("fusion_core",
		new Item(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
	public static final Item BIO_STABILIZER = register("bio_stabilizer",
		new Item(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
	public static final Item QUANTUM_CRYSTAL = register("quantum_crystal",
		new Item(new Item.Properties().rarity(Rarity.RARE)));
	public static final Item SINGULARITY_LENS = register("singularity_lens",
		new Item(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
	public static final Item QUANTUM_CORE = register("quantum_core",
		new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
	public static final Item IGNIS_THERMAL_BLADE = register("ignis_thermal_blade",
		new ExoWeaponItem(
			net.minecraft.world.item.Tiers.DIAMOND,
			ExoWeaponItem.Kind.IGNIS_BLADE,
			new Item.Properties().rarity(Rarity.RARE)
				.attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.DIAMOND, 4, -2.3f))
		));
	public static final Item ABYSSAL_HARPOON = register("abyssal_harpoon",
		new ExoWeaponItem(
			net.minecraft.world.item.Tiers.DIAMOND,
			ExoWeaponItem.Kind.ABYSSAL_HARPOON,
			new Item.Properties().rarity(Rarity.RARE)
				.attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.DIAMOND, 5, -2.5f))
		));
	public static final Item AETHERIUM_CRYSTAL = register("aetherium_crystal",
		new Item(new Item.Properties().rarity(Rarity.RARE)));
	public static final Item RAW_ARK_TITANIUM = register("raw_ark_titanium",
		new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
	public static final Item ARK_TITANIUM_INGOT = register("ark_titanium_ingot",
		new Item(new Item.Properties().rarity(Rarity.RARE)));
	public static final Item ARK_ENERGY_CELL = register("ark_energy_cell",
		new ArkEnergyCellItem(new Item.Properties()));
	public static final Item BIO_CHITIN = register("bio_chitin",
		new Item(new Item.Properties()));
	public static final Item ABYSSAL_SCALE = register("abyssal_scale",
		new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
	public static final Item STELLAR_SINGULARITY_MATRIX = register("stellar_singularity_matrix",
		new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
	public static final Item SINGULARITY_DESTABILIZER_COIL = register("singularity_destabilizer_coil",
		new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
	public static final Item PROTOSTAR_IGNITION_SEED = register("protostar_ignition_seed",
		new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

	// === ENTITY & BOSS SPAWN EGGS ===
	public static final Item SOLAR_SCORCHER_SPAWN_EGG = register("solar_scorcher_spawn_egg",
		new SpawnEggItem(ModEntities.SOLAR_SCORCHER, 0x2A0B05, 0xFF7B00, new Item.Properties()));
	public static final Item DUST_BURROWER_SPAWN_EGG = register("dust_burrower_spawn_egg",
		new SpawnEggItem(ModEntities.DUST_BURROWER, 0x8B3A22, 0xE68A45, new Item.Properties()));
	public static final Item BASALT_STALKER_SPAWN_EGG = register("basalt_stalker_spawn_egg",
		new SpawnEggItem(ModEntities.BASALT_STALKER, 0x241B19, 0xFF4500, new Item.Properties()));
	public static final Item PYROCLAST_GOLEM_SPAWN_EGG = register("pyroclast_golem_spawn_egg",
		new SpawnEggItem(ModEntities.PYROCLAST_GOLEM, 0x3D1E14, 0xFFB703, new Item.Properties()));
	public static final Item ABYSSAL_LURKER_SPAWN_EGG = register("abyssal_lurker_spawn_egg",
		new SpawnEggItem(ModEntities.ABYSSAL_LURKER, 0x09243A, 0x00E5FF, new Item.Properties()));
	public static final Item LUMINOUS_SEA_DRIFTER_SPAWN_EGG = register("luminous_sea_drifter_spawn_egg",
		new SpawnEggItem(ModEntities.LUMINOUS_SEA_DRIFTER, 0x0D4D6B, 0x7DF9FF, new Item.Properties()));
	public static final Item CRYO_PHASE_WISP_SPAWN_EGG = register("cryo_phase_wisp_spawn_egg",
		new SpawnEggItem(ModEntities.CRYO_PHASE_WISP, 0x1A183B, 0xC084FC, new Item.Properties()));
	public static final Item VOID_CRAWLER_SPAWN_EGG = register("void_crawler_spawn_egg",
		new SpawnEggItem(ModEntities.VOID_CRAWLER, 0x101326, 0x60A5FA, new Item.Properties()));
	public static final Item LUMINOUS_GRAZER_SPAWN_EGG = register("luminous_grazer_spawn_egg",
		new SpawnEggItem(ModEntities.LUMINOUS_GRAZER, 0x4E9F8B, 0xFDE047, new Item.Properties()));
	public static final Item AETHER_MANTA_SPAWN_EGG = register("aether_manta_spawn_egg",
		new SpawnEggItem(ModEntities.AETHER_MANTA, 0x26798E, 0xFEF08A, new Item.Properties()));
	public static final Item IGNIS_FOUNDRY_WARDEN_SPAWN_EGG = register("ignis_foundry_warden_spawn_egg",
		new SpawnEggItem(ModEntities.IGNIS_FOUNDRY_WARDEN, 0x4A0E0A, 0xFF5400, new Item.Properties()));
	public static final Item CHARYBDIS_LEVIATHAN_SPAWN_EGG = register("charybdis_leviathan_spawn_egg",
		new SpawnEggItem(ModEntities.CHARYBDIS_LEVIATHAN, 0x062038, 0x22D3EE, new Item.Properties()));
	public static final Item ORPHEUS_SENTINEL_SPAWN_EGG = register("orpheus_singularity_sentinel_spawn_egg",
		new SpawnEggItem(ModEntities.ORPHEUS_SINGULARITY_SENTINEL, 0x1E0D3B, 0xA855F7, new Item.Properties()));
	public static final Item EREBUS_ARK_COLOSSUS_SPAWN_EGG = register("erebus_ark_colossus_spawn_egg",
		new SpawnEggItem(ModEntities.EREBUS_ARK_COLOSSUS, 0x1D405C, 0xFACC15, new Item.Properties()));
	public static final Item MARTIAN_DUST_LEVIATHAN_SPAWN_EGG = register("martian_dust_leviathan_spawn_egg",
		new SpawnEggItem(ModEntities.MARTIAN_DUST_LEVIATHAN, 0x6E271A, 0x38BDF8, new Item.Properties()));

	public static final Item EXPEDITION_LOG_1 = register("expedition_log_1",
		new ExpeditionLogItem(1, new Item.Properties().stacksTo(1)));
	public static final Item EXPEDITION_LOG_2 = register("expedition_log_2",
		new ExpeditionLogItem(2, new Item.Properties().stacksTo(1)));
	public static final Item EXPEDITION_LOG_3 = register("expedition_log_3",
		new ExpeditionLogItem(3, new Item.Properties().stacksTo(1)));
	public static final Item EXPEDITION_LOG_4 = register("expedition_log_4",
		new ExpeditionLogItem(4, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
	public static final Item EXPEDITION_LOG_5 = register("expedition_log_5",
		new ExpeditionLogItem(5, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
	public static final Item EXPEDITION_LOG_6 = register("expedition_log_6",
		new ExpeditionLogItem(6, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

	private static final Map<ExoplanetRoute, Item> COORDINATE_CARDS = new EnumMap<>(ExoplanetRoute.class);

	static {
		for (ExoplanetRoute route : ExoplanetRoute.values()) {
			COORDINATE_CARDS.put(
				route,
				register("coordinate_card_" + route.id(), new CoordinateCardItem(route, new Item.Properties().stacksTo(1)))
			);
		}
	}

	private static final int LEAD_SUIT_DURABILITY_MULTIPLIER = 16;
	private static final int SPECIALIZED_SUIT_DURABILITY_MULTIPLIER = 22;

	public static final Item LEAD_HELMET = registerSuitPiece(
		"lead_helmet", ArmorItem.Type.HELMET, LEAD_SUIT_DURABILITY_MULTIPLIER,
		props -> new LeadArmorItem(ModArmorMaterials.LEAD_SUIT, ArmorItem.Type.HELMET, props)
	);
	public static final Item LEAD_CHESTPLATE = registerSuitPiece(
		"lead_chestplate", ArmorItem.Type.CHESTPLATE, LEAD_SUIT_DURABILITY_MULTIPLIER,
		props -> new LeadArmorItem(ModArmorMaterials.LEAD_SUIT, ArmorItem.Type.CHESTPLATE, props)
	);
	public static final Item LEAD_LEGGINGS = registerSuitPiece(
		"lead_leggings", ArmorItem.Type.LEGGINGS, LEAD_SUIT_DURABILITY_MULTIPLIER,
		props -> new LeadArmorItem(ModArmorMaterials.LEAD_SUIT, ArmorItem.Type.LEGGINGS, props)
	);
	public static final Item LEAD_BOOTS = registerSuitPiece(
		"lead_boots", ArmorItem.Type.BOOTS, LEAD_SUIT_DURABILITY_MULTIPLIER,
		props -> new LeadArmorItem(ModArmorMaterials.LEAD_SUIT, ArmorItem.Type.BOOTS, props)
	);

	public static final Item THERMAL_HELMET = registerSuitPiece(
		"thermal_helmet", ArmorItem.Type.HELMET, SPECIALIZED_SUIT_DURABILITY_MULTIPLIER,
		props -> new ThermalArmorItem(ModArmorMaterials.THERMAL_SUIT, ArmorItem.Type.HELMET, props)
	);
	public static final Item THERMAL_CHESTPLATE = registerSuitPiece(
		"thermal_chestplate", ArmorItem.Type.CHESTPLATE, SPECIALIZED_SUIT_DURABILITY_MULTIPLIER,
		props -> new ThermalArmorItem(ModArmorMaterials.THERMAL_SUIT, ArmorItem.Type.CHESTPLATE, props)
	);
	public static final Item THERMAL_LEGGINGS = registerSuitPiece(
		"thermal_leggings", ArmorItem.Type.LEGGINGS, SPECIALIZED_SUIT_DURABILITY_MULTIPLIER,
		props -> new ThermalArmorItem(ModArmorMaterials.THERMAL_SUIT, ArmorItem.Type.LEGGINGS, props)
	);
	public static final Item THERMAL_BOOTS = registerSuitPiece(
		"thermal_boots", ArmorItem.Type.BOOTS, SPECIALIZED_SUIT_DURABILITY_MULTIPLIER,
		props -> new ThermalArmorItem(ModArmorMaterials.THERMAL_SUIT, ArmorItem.Type.BOOTS, props)
	);

	public static final Item PRESSURE_HELMET = registerSuitPiece(
		"pressure_helmet", ArmorItem.Type.HELMET, SPECIALIZED_SUIT_DURABILITY_MULTIPLIER,
		props -> new PressureArmorItem(ModArmorMaterials.PRESSURE_SUIT, ArmorItem.Type.HELMET, props)
	);
	public static final Item PRESSURE_CHESTPLATE = registerSuitPiece(
		"pressure_chestplate", ArmorItem.Type.CHESTPLATE, SPECIALIZED_SUIT_DURABILITY_MULTIPLIER,
		props -> new PressureArmorItem(ModArmorMaterials.PRESSURE_SUIT, ArmorItem.Type.CHESTPLATE, props)
	);
	public static final Item PRESSURE_LEGGINGS = registerSuitPiece(
		"pressure_leggings", ArmorItem.Type.LEGGINGS, SPECIALIZED_SUIT_DURABILITY_MULTIPLIER,
		props -> new PressureArmorItem(ModArmorMaterials.PRESSURE_SUIT, ArmorItem.Type.LEGGINGS, props)
	);
	public static final Item PRESSURE_BOOTS = registerSuitPiece(
		"pressure_boots", ArmorItem.Type.BOOTS, SPECIALIZED_SUIT_DURABILITY_MULTIPLIER,
		props -> new PressureArmorItem(ModArmorMaterials.PRESSURE_SUIT, ArmorItem.Type.BOOTS, props)
	);

	// === EXO-CULINARY & PLANETARY NUTRITION ===
	public static final Item COMPRESSED_SPACE_RATION = register("compressed_space_ration",
		new ExoFoodItem(
			new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.55f).build()),
			"tooltip.galacticpurpose.food_ration",
			ChatFormatting.GRAY
		));
	public static final Item HYDROPONIC_MARS_STEW = register("hydroponic_mars_stew",
		new ExoFoodItem(
			new Item.Properties().food(new FoodProperties.Builder()
				.nutrition(7)
				.saturationModifier(0.75f)
				.effect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 0), 1.0f)
				.build()),
			"tooltip.galacticpurpose.food_mars_stew",
			ChatFormatting.GREEN
		));
	public static final Item ROASTED_EMBER_CAP = register("roasted_ember_cap",
		new ExoFoodItem(
			new Item.Properties().food(new FoodProperties.Builder()
				.nutrition(6)
				.saturationModifier(0.75f)
				.effect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 240, 0), 1.0f)
				.build()),
			"tooltip.galacticpurpose.food_ember_cap",
			ChatFormatting.GOLD
		));
	public static final Item ABYSSAL_KELP_WRAP = register("abyssal_kelp_wrap",
		new ExoFoodItem(
			new Item.Properties().food(new FoodProperties.Builder()
				.nutrition(6)
				.saturationModifier(0.65f)
				.effect(new MobEffectInstance(MobEffects.WATER_BREATHING, 240, 0), 1.0f)
				.build()),
			"tooltip.galacticpurpose.food_kelp_wrap",
			ChatFormatting.AQUA
		));
	public static final Item RAW_DRIFTER_FILLET = register("raw_drifter_fillet",
		new ExoFoodItem(
			new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.2f).build()),
			"tooltip.galacticpurpose.food_raw_drifter",
			ChatFormatting.DARK_AQUA
		));
	public static final Item COOKED_DRIFTER_FILLET = register("cooked_drifter_fillet",
		new ExoFoodItem(
			new Item.Properties().food(new FoodProperties.Builder()
				.nutrition(8)
				.saturationModifier(0.8f)
				.effect(new MobEffectInstance(MobEffects.NIGHT_VISION, 360, 0), 1.0f)
				.build()),
			"tooltip.galacticpurpose.food_drifter_fillet",
			ChatFormatting.AQUA
		));
	public static final Item CRYO_SPORE_NECTAR = register("cryo_spore_nectar",
		new ExoFoodItem(
			new Item.Properties().food(new FoodProperties.Builder()
				.nutrition(6)
				.saturationModifier(0.7f)
				.alwaysEdible()
				.effect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0), 1.0f)
				.effect(new MobEffectInstance(MobEffects.ABSORPTION, 240, 0), 1.0f)
				.build()),
			"tooltip.galacticpurpose.food_cryo_nectar",
			ChatFormatting.LIGHT_PURPLE
		));
	public static final Item AETHER_FRUIT = register("aether_fruit",
		new ExoFoodItem(
			new Item.Properties().food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.8f).build()),
			"tooltip.galacticpurpose.food_aether_fruit",
			ChatFormatting.YELLOW
		));
	public static final Item GOLDEN_SANCTUARY_NECTAR = register("golden_sanctuary_nectar",
		new ExoFoodItem(
			new Item.Properties().rarity(Rarity.UNCOMMON).food(new FoodProperties.Builder()
				.nutrition(8)
				.saturationModifier(1.0f)
				.alwaysEdible()
				.effect(new MobEffectInstance(MobEffects.REGENERATION, 160, 0), 1.0f)
				.effect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 0), 1.0f)
				.build()),
			"tooltip.galacticpurpose.food_golden_nectar",
			ChatFormatting.GOLD
		));
	public static final Item RAW_GRAZER_MEAT = register("raw_grazer_meat",
		new ExoFoodItem(
			new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3f).build()),
			"tooltip.galacticpurpose.food_raw_grazer",
			ChatFormatting.YELLOW
		));
	public static final Item GRAZER_STEAK = register("grazer_steak",
		new ExoFoodItem(
			new Item.Properties().food(new FoodProperties.Builder().nutrition(9).saturationModifier(0.9f).build()),
			"tooltip.galacticpurpose.food_grazer_steak",
			ChatFormatting.GREEN
		));
	public static final Item ARK_FEAST = register("ark_feast",
		new ExoFoodItem(
			new Item.Properties().rarity(Rarity.RARE).food(new FoodProperties.Builder()
				.nutrition(12)
				.saturationModifier(1.1f)
				.alwaysEdible()
				.effect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1), 1.0f)
				.effect(new MobEffectInstance(MobEffects.ABSORPTION, 900, 0), 1.0f)
				.build()),
			"tooltip.galacticpurpose.food_ark_feast",
			ChatFormatting.LIGHT_PURPLE
		));

	private ModItems() {
	}

	private static Item registerSuitPiece(
		String id,
		ArmorItem.Type type,
		int durabilityMultiplier,
		Function<Item.Properties, Item> factory
	) {
		return register(id, factory.apply(new Item.Properties().durability(type.getDurability(durabilityMultiplier))));
	}

	private static Item register(String id, Item item) {
		return Registry.register(BuiltInRegistries.ITEM, GalacticPurpose.id(id), item);
	}

	public static Item forCoordinateCard(ExoplanetRoute route) {
		return COORDINATE_CARDS.get(route);
	}

	public static void register() {
		EnergyStorage.ITEM.registerForItems(
			(stack, ctx) -> CreativeEnergyCellItem.INFINITE_SOURCE,
			CREATIVE_ENERGY_CELL
		);
		EnergyStorage.ITEM.registerForItems(
			(stack, ctx) -> SimpleEnergyItem.createStorage(
				ctx,
				SuitEnergyHelper.SUIT_CAPACITY,
				SuitEnergyHelper.SUIT_MAX_IO,
				SuitEnergyHelper.SUIT_MAX_IO
			),
			LEAD_CHESTPLATE,
			THERMAL_CHESTPLATE,
			PRESSURE_CHESTPLATE
		);
	}
}
