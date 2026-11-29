package com.galacticpurpose.registry;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.menu.AetherReactorMenu;
import com.galacticpurpose.menu.BioDistillerMenu;
import com.galacticpurpose.menu.NutriSynthesizerMenu;
import com.galacticpurpose.menu.StarshipMenu;
import com.galacticpurpose.menu.StellarControlMenu;
import com.galacticpurpose.menu.TerraformingMachineMenu;
import com.galacticpurpose.menu.WormholeCoreMenu;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.inventory.MenuType;

/**
 * Registers server/client screen handler menu types.
 */
public final class ModMenus {
	public static final MenuType<TerraformingMachineMenu> TERRAFORMING_MACHINE = Registry.register(
		BuiltInRegistries.MENU,
		GalacticPurpose.id("terraforming_machine"),
		new ExtendedScreenHandlerType<>(TerraformingMachineMenu::new, BlockPos.STREAM_CODEC)
	);
	public static final MenuType<BioDistillerMenu> BIO_DISTILLER = Registry.register(
		BuiltInRegistries.MENU,
		GalacticPurpose.id("bio_distiller"),
		new ExtendedScreenHandlerType<>(BioDistillerMenu::new, BlockPos.STREAM_CODEC)
	);
	public static final MenuType<NutriSynthesizerMenu> NUTRI_SYNTHESIZER = Registry.register(
		BuiltInRegistries.MENU,
		GalacticPurpose.id("nutri_synthesizer"),
		new ExtendedScreenHandlerType<>(NutriSynthesizerMenu::new, BlockPos.STREAM_CODEC)
	);
	public static final MenuType<AetherReactorMenu> AETHER_REACTOR = Registry.register(
		BuiltInRegistries.MENU,
		GalacticPurpose.id("aether_reactor"),
		new ExtendedScreenHandlerType<>(AetherReactorMenu::new, BlockPos.STREAM_CODEC)
	);
	public static final MenuType<WormholeCoreMenu> WORMHOLE_CORE = Registry.register(
		BuiltInRegistries.MENU,
		GalacticPurpose.id("wormhole_core"),
		new ExtendedScreenHandlerType<>(WormholeCoreMenu::new, BlockPos.STREAM_CODEC)
	);
	public static final MenuType<StarshipMenu> STARSHIP = Registry.register(
		BuiltInRegistries.MENU,
		GalacticPurpose.id("starship"),
		new ExtendedScreenHandlerType<>(StarshipMenu::new, ByteBufCodecs.VAR_INT)
	);
	public static final MenuType<StellarControlMenu> STELLAR_CONTROL = Registry.register(
		BuiltInRegistries.MENU,
		GalacticPurpose.id("stellar_control"),
		new ExtendedScreenHandlerType<>(StellarControlMenu::new, BlockPos.STREAM_CODEC)
	);
	public static final MenuType<com.galacticpurpose.menu.DeepSpaceTelescopeMenu> DEEP_SPACE_TELESCOPE = Registry.register(
		BuiltInRegistries.MENU,
		GalacticPurpose.id("deep_space_telescope"),
		new ExtendedScreenHandlerType<>(com.galacticpurpose.menu.DeepSpaceTelescopeMenu::new, BlockPos.STREAM_CODEC)
	);
	public static final MenuType<com.galacticpurpose.menu.StarshipWorkbenchMenu> STARSHIP_WORKBENCH = Registry.register(
		BuiltInRegistries.MENU,
		GalacticPurpose.id("starship_workbench"),
		new ExtendedScreenHandlerType<>(com.galacticpurpose.menu.StarshipWorkbenchMenu::new, BlockPos.STREAM_CODEC)
	);
	public static final MenuType<com.galacticpurpose.menu.ExpeditionBackpackMenu> EXPEDITION_BACKPACK = Registry.register(
		BuiltInRegistries.MENU,
		GalacticPurpose.id("expedition_backpack"),
		new ExtendedScreenHandlerType<>(com.galacticpurpose.menu.ExpeditionBackpackMenu::new, ByteBufCodecs.VAR_INT)
	);

	private ModMenus() {
	}

	public static void register() {
		// Class initialization performs static registry bindings.
	}
}
