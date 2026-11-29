package com.galacticpurpose.registry;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.block.AetherReactorCoreBlockEntity;
import com.galacticpurpose.block.AetherReactorPortBlockEntity;
import com.galacticpurpose.block.ArkBiosphereCoreBlockEntity;
import com.galacticpurpose.block.BioDistillerBlockEntity;
import com.galacticpurpose.block.DeepSpaceTelescopeBlockEntity;
import com.galacticpurpose.block.NutriSynthesizerBlockEntity;
import com.galacticpurpose.block.SolarFluxGeneratorBlockEntity;
import com.galacticpurpose.block.StarshipCargoLockerBlockEntity;
import com.galacticpurpose.block.StellarControlConsoleBlockEntity;
import com.galacticpurpose.block.SuitChargerBlockEntity;
import com.galacticpurpose.block.TerraformingMachineBlockEntity;
import com.galacticpurpose.block.WormholeCoreBlockEntity;
import com.galacticpurpose.block.WormholeEnergyInjectorBlockEntity;
import com.galacticpurpose.terraforming.TerraformingMachineType;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import team.reborn.energy.api.EnergyStorage;

import java.util.EnumMap;
import java.util.Map;

/**
 * Registers block entities and their TeamReborn Energy storage lookups.
 */
public final class ModBlockEntities {
	private static final Map<TerraformingMachineType, BlockEntityType<TerraformingMachineBlockEntity>> MACHINES =
		new EnumMap<>(TerraformingMachineType.class);

	public static final BlockEntityType<BioDistillerBlockEntity> BIO_DISTILLER = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("bio_distiller"),
		BlockEntityType.Builder.of(BioDistillerBlockEntity::new, ModBlocks.BIO_DISTILLER).build(null)
	);
	public static final BlockEntityType<DeepSpaceTelescopeBlockEntity> DEEP_SPACE_TELESCOPE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("deep_space_telescope"),
		BlockEntityType.Builder.of(DeepSpaceTelescopeBlockEntity::new, ModBlocks.DEEP_SPACE_TELESCOPE).build(null)
	);
	public static final BlockEntityType<WormholeCoreBlockEntity> WORMHOLE_CORE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("wormhole_core"),
		BlockEntityType.Builder.of(WormholeCoreBlockEntity::new, ModBlocks.WORMHOLE_CORE).build(null)
	);
	public static final BlockEntityType<WormholeEnergyInjectorBlockEntity> WORMHOLE_INJECTOR = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("wormhole_injector"),
		BlockEntityType.Builder.of(WormholeEnergyInjectorBlockEntity::new, ModBlocks.WORMHOLE_INJECTOR).build(null)
	);
	public static final BlockEntityType<SolarFluxGeneratorBlockEntity> SOLAR_FLUX_GENERATOR = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("solar_flux_generator"),
		BlockEntityType.Builder.of(SolarFluxGeneratorBlockEntity::new, ModBlocks.SOLAR_FLUX_GENERATOR).build(null)
	);
	public static final BlockEntityType<StarshipCargoLockerBlockEntity> STARSHIP_CARGO_LOCKER = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("starship_cargo_locker"),
		BlockEntityType.Builder.of(StarshipCargoLockerBlockEntity::new, ModBlocks.STARSHIP_CARGO_LOCKER).build(null)
	);
	public static final BlockEntityType<SuitChargerBlockEntity> SUIT_CHARGER = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("suit_charger"),
		BlockEntityType.Builder.of(SuitChargerBlockEntity::new, ModBlocks.SUIT_CHARGER).build(null)
	);
	public static final BlockEntityType<NutriSynthesizerBlockEntity> NUTRI_SYNTHESIZER = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("nutri_synthesizer"),
		BlockEntityType.Builder.of(NutriSynthesizerBlockEntity::new, ModBlocks.NUTRI_SYNTHESIZER).build(null)
	);
	public static final BlockEntityType<AetherReactorCoreBlockEntity> AETHER_REACTOR_CORE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("aether_reactor_core"),
		BlockEntityType.Builder.of(AetherReactorCoreBlockEntity::new, ModBlocks.AETHER_REACTOR_CORE).build(null)
	);
	public static final BlockEntityType<AetherReactorPortBlockEntity> AETHER_REACTOR_PORT = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("aether_reactor_port"),
		BlockEntityType.Builder.of(AetherReactorPortBlockEntity::new, ModBlocks.AETHER_REACTOR_PORT).build(null)
	);
	public static final BlockEntityType<StellarControlConsoleBlockEntity> STELLAR_CONTROL_CONSOLE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("stellar_control_console"),
		BlockEntityType.Builder.of(StellarControlConsoleBlockEntity::new, ModBlocks.STELLAR_CONTROL_CONSOLE).build(null)
	);
	public static final BlockEntityType<ArkBiosphereCoreBlockEntity> ARK_BIOSPHERE_CORE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("ark_biosphere_core"),
		BlockEntityType.Builder.of(ArkBiosphereCoreBlockEntity::new, ModBlocks.ARK_BIOSPHERE_CORE).build(null)
	);
	public static final BlockEntityType<com.galacticpurpose.block.FluxCableBlockEntity> FLUX_CABLE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("flux_cable"),
		BlockEntityType.Builder.of(
			com.galacticpurpose.block.FluxCableBlockEntity::new,
			ModBlocks.FLUX_CABLE,
			ModBlocks.SUPERCONDUCTOR_CABLE
		).build(null)
	);
	public static final BlockEntityType<com.galacticpurpose.block.MagnetosphereTowerBlockEntity> MAGNETOSPHERE_TOWER = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("magnetosphere_tower"),
		BlockEntityType.Builder.of(
			com.galacticpurpose.block.MagnetosphereTowerBlockEntity::new,
			ModBlocks.MAGNETOSPHERE_TOWER
		).build(null)
	);
	public static final BlockEntityType<com.galacticpurpose.block.SolarArrayCoreBlockEntity> SOLAR_ARRAY_CORE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("solar_array_core"),
		BlockEntityType.Builder.of(
			com.galacticpurpose.block.SolarArrayCoreBlockEntity::new,
			ModBlocks.SOLAR_ARRAY_CORE
		).build(null)
	);
	public static final BlockEntityType<com.galacticpurpose.block.FuelTurbineCoreBlockEntity> FUEL_TURBINE_CORE = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("fuel_turbine_core"),
		BlockEntityType.Builder.of(
			com.galacticpurpose.block.FuelTurbineCoreBlockEntity::new,
			ModBlocks.FUEL_TURBINE_CORE
		).build(null)
	);
	public static final BlockEntityType<com.galacticpurpose.block.StarshipWorkbenchBlockEntity> STARSHIP_WORKBENCH = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE,
		GalacticPurpose.id("starship_workbench"),
		BlockEntityType.Builder.of(
			com.galacticpurpose.block.StarshipWorkbenchBlockEntity::new,
			ModBlocks.STARSHIP_WORKBENCH
		).build(null)
	);

	static {
		for (TerraformingMachineType type : TerraformingMachineType.values()) {
			BlockEntityType<TerraformingMachineBlockEntity> beType = Registry.register(
				BuiltInRegistries.BLOCK_ENTITY_TYPE,
				GalacticPurpose.id(type.id()),
				BlockEntityType.Builder.of(
					(pos, state) -> new TerraformingMachineBlockEntity(type, pos, state),
					ModBlocks.forMachine(type)
				).build(null)
			);
			MACHINES.put(type, beType);
		}
	}

	private ModBlockEntities() {
	}

	public static BlockEntityType<TerraformingMachineBlockEntity> forMachine(TerraformingMachineType type) {
		return MACHINES.get(type);
	}

	public static void register() {
		// Directional Energy Ports matching each block's physical socket & glass/emitter geometry!
		for (BlockEntityType<TerraformingMachineBlockEntity> beType : MACHINES.values()) {
			EnergyStorage.SIDED.registerForBlockEntity(
				(be, side) -> (side == null || side == net.minecraft.core.Direction.UP) ? be.energyStorage() : null,
				beType
			);
			ItemStorage.SIDED.registerForBlockEntity(InventoryStorage::of, beType);
		}
		EnergyStorage.SIDED.registerForBlockEntity(
			(be, side) -> (side == null || side == net.minecraft.core.Direction.UP) ? be.energyStorage() : null,
			BIO_DISTILLER
		);
		EnergyStorage.SIDED.registerForBlockEntity(
			(be, side) -> be.energyStorage(),
			STARSHIP_WORKBENCH
		);
		ItemStorage.SIDED.registerForBlockEntity(InventoryStorage::of, STARSHIP_WORKBENCH);
		ItemStorage.SIDED.registerForBlockEntity(InventoryStorage::of, BIO_DISTILLER);
		EnergyStorage.SIDED.registerForBlockEntity(
			(be, side) -> {
				if (side == null) return be.energyStorage();
				if (side == net.minecraft.core.Direction.UP) return null;
				var facing = be.getBlockState().getOptionalValue(com.galacticpurpose.block.DeepSpaceTelescopeBlock.FACING).orElse(null);
				return side == facing ? null : be.energyStorage();
			},
			DEEP_SPACE_TELESCOPE
		);
		ItemStorage.SIDED.registerForBlockEntity(InventoryStorage::of, DEEP_SPACE_TELESCOPE);
		EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.energyStorage(), FLUX_CABLE);
		EnergyStorage.SIDED.registerForBlockEntity(
			(be, side) -> side == net.minecraft.core.Direction.UP ? null : be.energyStorage(),
			MAGNETOSPHERE_TOWER
		);
		EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.energyStorage(), WORMHOLE_CORE);
		ItemStorage.SIDED.registerForBlockEntity(InventoryStorage::of, WORMHOLE_CORE);
		EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.coreProxy(), WORMHOLE_INJECTOR);
		EnergyStorage.SIDED.registerForBlockEntity(
			(be, side) -> side == net.minecraft.core.Direction.UP ? null : be.energyStorage(),
			SOLAR_FLUX_GENERATOR
		);
		EnergyStorage.SIDED.registerForBlockEntity(
			(be, side) -> side == net.minecraft.core.Direction.UP ? null : be.energyStorage(),
			SOLAR_ARRAY_CORE
		);
		EnergyStorage.SIDED.registerForBlockEntity(
			(be, side) -> side == net.minecraft.core.Direction.UP ? null : be.energyStorage(),
			FUEL_TURBINE_CORE
		);
		EnergyStorage.SIDED.registerForBlockEntity(
			(be, side) -> side == net.minecraft.core.Direction.UP ? null : be.energyStorage(),
			SUIT_CHARGER
		);
		EnergyStorage.SIDED.registerForBlockEntity(
			(be, side) -> (side == null || side == net.minecraft.core.Direction.UP) ? be.energyStorage() : null,
			NUTRI_SYNTHESIZER
		);
		ItemStorage.SIDED.registerForBlockEntity(InventoryStorage::of, NUTRI_SYNTHESIZER);
		EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.energyStorage(), AETHER_REACTOR_CORE);
		EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.energyProxy(), AETHER_REACTOR_PORT);
		EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.energyStorage(), STELLAR_CONTROL_CONSOLE);
		ItemStorage.SIDED.registerForBlockEntity(InventoryStorage::of, STELLAR_CONTROL_CONSOLE);
		EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.energyStorage(), ARK_BIOSPHERE_CORE);
	}
}
