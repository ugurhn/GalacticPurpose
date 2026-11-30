package com.galacticpurpose.client;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.client.hud.ClientClimateState;
import com.galacticpurpose.client.hud.ClientExoplanetState;
import com.galacticpurpose.client.hud.ClientMarsState;
import com.galacticpurpose.client.hud.ClientOrbitalTransitState;
import com.galacticpurpose.client.hud.ClientProgressionState;
import com.galacticpurpose.client.hud.ClientStellarState;
import com.galacticpurpose.client.hud.ClimateHudOverlay;
import com.galacticpurpose.client.hud.ExoplanetHudOverlay;
import com.galacticpurpose.client.hud.MarsHudOverlay;
import com.galacticpurpose.client.hud.MissionObjectiveHudOverlay;
import com.galacticpurpose.client.hud.StarshipCockpitHud;
import com.galacticpurpose.client.hud.SuitVisorHudOverlay;
import com.galacticpurpose.client.particle.GalacticGlowParticle;
import com.galacticpurpose.client.render.AetherReactorBlockEntityRenderer;
import com.galacticpurpose.client.render.ClientCameraShake;
import com.galacticpurpose.client.render.ExoCreatureModel;
import com.galacticpurpose.client.render.ExoMobRenderer;
import com.galacticpurpose.client.render.GalacticShaders;
import com.galacticpurpose.client.render.InterstellarShipRenderer;
import com.galacticpurpose.client.render.OrbitalShipPlumeRenderer;
import com.galacticpurpose.client.render.SingularityCollapseRenderer;
import com.galacticpurpose.client.render.StarshipSeatRenderer;
import com.galacticpurpose.client.render.WormholeCoreBlockEntityRenderer;
import com.galacticpurpose.client.render.WormholeHologramRenderer;
import com.galacticpurpose.client.screen.AetherReactorScreen;
import com.galacticpurpose.client.screen.BioDistillerScreen;
import com.galacticpurpose.client.screen.MissionCodexScreen;
import com.galacticpurpose.client.screen.NutriSynthesizerScreen;
import com.galacticpurpose.client.screen.StarshipScreen;
import com.galacticpurpose.client.screen.StellarControlScreen;
import com.galacticpurpose.client.screen.TerraformingMachineScreen;
import com.galacticpurpose.client.screen.WormholeCoreScreen;
import com.galacticpurpose.client.sky.ErebusDimensionEffects;
import com.galacticpurpose.client.sky.ErebusSkyRenderer;
import com.galacticpurpose.client.sky.OrbitalTransitSkyRenderer;
import com.galacticpurpose.client.sound.ClientSoundController;
import com.galacticpurpose.item.MissionCodexItem;
import com.galacticpurpose.network.ClientSoundEventPayload;
import com.galacticpurpose.network.ClimateSyncPayload;
import com.galacticpurpose.network.ExoplanetSyncPayload;
import com.galacticpurpose.network.MarsSyncPayload;
import com.galacticpurpose.network.OrbitalTransitSyncPayload;
import com.galacticpurpose.network.ProgressionSyncPayload;
import com.galacticpurpose.network.StellarSyncPayload;
import com.galacticpurpose.registry.ModBlockEntities;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModEntities;
import com.galacticpurpose.registry.ModMenus;
import com.galacticpurpose.registry.ModParticles;
import com.galacticpurpose.ship.OrbitalTransitManager;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.DimensionRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side entrypoint responsible for HUD overlays, screens, block render layers, and sky tinting.
 */
public class GalacticPurposeClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(ModMenus.TERRAFORMING_MACHINE, TerraformingMachineScreen::new);
		MenuScreens.register(ModMenus.BIO_DISTILLER, BioDistillerScreen::new);
		MenuScreens.register(ModMenus.NUTRI_SYNTHESIZER, NutriSynthesizerScreen::new);
		MenuScreens.register(ModMenus.AETHER_REACTOR, AetherReactorScreen::new);
		MenuScreens.register(ModMenus.WORMHOLE_CORE, WormholeCoreScreen::new);
		MenuScreens.register(ModMenus.STARSHIP, StarshipScreen::new);
		MenuScreens.register(ModMenus.STELLAR_CONTROL, StellarControlScreen::new);
		MenuScreens.register(ModMenus.DEEP_SPACE_TELESCOPE, com.galacticpurpose.client.screen.DeepSpaceTelescopeScreen::new);
		MenuScreens.register(ModMenus.STARSHIP_WORKBENCH, com.galacticpurpose.client.screen.StarshipWorkbenchScreen::new);
		MenuScreens.register(ModMenus.EXPEDITION_BACKPACK, com.galacticpurpose.client.screen.ExpeditionBackpackScreen::new);
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FLUX_CABLE, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.SUPERCONDUCTOR_CABLE, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.LEADED_GLASS, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.LEADED_DOOR, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.REINFORCED_VIEWPORT_GLASS, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WORMHOLE_PORTAL, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.MARS_BIO_BLOOM, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.EMBER_CAP_MUSHROOM, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.LUMINESCENT_SEA_POD, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.FROZEN_QUANTUM_SPIRE, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.SANCTUARY_BLOSSOM, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.AETHERWOOD_LEAVES, RenderType.cutoutMipped());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.AETHERWOOD_SAPLING, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.STARSHIP_GRATE, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WORMHOLE_STABILIZER_PYLON, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.WORMHOLE_INJECTOR, RenderType.cutout());

		BlockEntityRendererRegistry.register(ModBlockEntities.AETHER_REACTOR_CORE, AetherReactorBlockEntityRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.WORMHOLE_CORE, WormholeCoreBlockEntityRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.MAGNETOSPHERE_TOWER, com.galacticpurpose.client.render.MagnetosphereTowerRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.STARSHIP_WORKBENCH, com.galacticpurpose.client.render.ShipyardBlockEntityRenderer::new);
		EntityRendererRegistry.register(ModEntities.SINGULARITY_COLLAPSE, SingularityCollapseRenderer::new);
		EntityRendererRegistry.register(ModEntities.INTERSTELLAR_SHIP, InterstellarShipRenderer::new);
		EntityRendererRegistry.register(ModEntities.STARSHIP_SEAT, StarshipSeatRenderer::new);
		EntityRendererRegistry.register(ModEntities.WORMHOLE_DRONE, com.galacticpurpose.client.render.WormholeDroneRenderer::new);
		registerExoEntityRenderers();
		GalacticShaders.register();
		ParticleFactoryRegistry.getInstance().register(ModParticles.PLASMA_PLUME, GalacticGlowParticle::plasmaPlume);
		ParticleFactoryRegistry.getInstance().register(ModParticles.REENTRY_EMBER, GalacticGlowParticle::reentryEmber);
		ParticleFactoryRegistry.getInstance().register(ModParticles.RADIATION_SPARK, GalacticGlowParticle::radiationSpark);
		ParticleFactoryRegistry.getInstance().register(ModParticles.AETHER_MOTE, GalacticGlowParticle::aetherMote);
		StarshipCockpitHud.registerKeyBindings();
		MissionObjectiveHudOverlay.registerKeyBindings();
		com.galacticpurpose.client.sound.NasaAudioBank.preloadAllAsync();
		MissionCodexItem.setClientHooks(MissionCodexScreen::open, WormholeHologramRenderer::toggleAt);
		com.galacticpurpose.item.ExpeditionLogItem.setClientOpener(com.galacticpurpose.client.screen.ExpeditionLogScreen::open);
		com.galacticpurpose.item.StructureAssemblerItem.setClientHologramStarter(WormholeHologramRenderer::ensureShown);
		WorldRenderEvents.AFTER_TRANSLUCENT.register(WormholeHologramRenderer::render);
		WorldRenderEvents.AFTER_TRANSLUCENT.register(OrbitalShipPlumeRenderer::render);
		ClientTickEvents.END_CLIENT_TICK.register(ClientSoundController::tick);
		ClientTickEvents.END_CLIENT_TICK.register(ClientCameraShake::tick);
		ClientTickEvents.END_CLIENT_TICK.register(StarshipCockpitHud::tickInput);
		ClientTickEvents.END_CLIENT_TICK.register(MissionObjectiveHudOverlay::tickInput);

		ClientPlayNetworking.registerGlobalReceiver(ClimateSyncPayload.TYPE, (payload, context) ->
			context.client().execute(() -> ClientClimateState.apply(payload)));
		ClientPlayNetworking.registerGlobalReceiver(MarsSyncPayload.TYPE, (payload, context) ->
			context.client().execute(() -> ClientMarsState.apply(payload)));
		ClientPlayNetworking.registerGlobalReceiver(
			com.galacticpurpose.network.MarsStageTransitionPayload.TYPE,
			(payload, context) -> context.client().execute(() -> ClientMarsState.triggerStageTransition(payload))
		);
		ClientPlayNetworking.registerGlobalReceiver(ExoplanetSyncPayload.TYPE, (payload, context) ->
			context.client().execute(() -> ClientExoplanetState.apply(payload)));
		ClientPlayNetworking.registerGlobalReceiver(OrbitalTransitSyncPayload.TYPE, (payload, context) ->
			context.client().execute(() -> ClientOrbitalTransitState.apply(payload)));
		ClientPlayNetworking.registerGlobalReceiver(StellarSyncPayload.TYPE, (payload, context) ->
			context.client().execute(() -> ClientStellarState.apply(payload)));
		ClientPlayNetworking.registerGlobalReceiver(ProgressionSyncPayload.TYPE, (payload, context) ->
			context.client().execute(() -> ClientProgressionState.apply(payload)));
		ClientPlayNetworking.registerGlobalReceiver(ClientSoundEventPayload.TYPE, (payload, context) ->
			context.client().execute(() -> ClientSoundController.handleSoundEvent(payload)));

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ClientClimateState.reset();
			ClientMarsState.reset();
			ClientExoplanetState.reset();
			ClientOrbitalTransitState.reset();
			ClientStellarState.reset();
			ClientProgressionState.reset();
			ClientSoundController.reset();
			ClientCameraShake.reset();
			WormholeHologramRenderer.clear();
		});

		HudRenderCallback.EVENT.register(SuitVisorHudOverlay::render);
		HudRenderCallback.EVENT.register(ClimateHudOverlay::render);
		HudRenderCallback.EVENT.register(MarsHudOverlay::render);
		HudRenderCallback.EVENT.register(ExoplanetHudOverlay::render);
		HudRenderCallback.EVENT.register(MissionObjectiveHudOverlay::render);
		HudRenderCallback.EVENT.register(WormholeHologramRenderer::renderHudOverlay);
		HudRenderCallback.EVENT.register(StarshipCockpitHud::render);
		registerExoplanetRendering();
		DimensionRenderingRegistry.registerDimensionEffects(
			GalacticPurpose.id("mars"),
			new net.minecraft.client.renderer.DimensionSpecialEffects.OverworldEffects()
		);
		DimensionRenderingRegistry.registerDimensionEffects(
			GalacticPurpose.id("orbital_transit"),
			new ErebusDimensionEffects(Float.NaN, new Vec3(0.01, 0.01, 0.02), true)
		);
		DimensionRenderingRegistry.registerSkyRenderer(
			OrbitalTransitManager.ORBITAL_TRANSIT_KEY,
			new OrbitalTransitSkyRenderer()
		);
		GalacticPurpose.LOGGER.info("Galactic Purpose client initialized.");
	}

	private static void registerExoEntityRenderers() {
		registerExoMob(ModEntities.SOLAR_SCORCHER, "solar_scorcher", ExoCreatureModel.RigType.SOLAR_SCORCHER, 0.5f, 1.0f);
		registerExoMob(ModEntities.DUST_BURROWER, "dust_burrower", ExoCreatureModel.RigType.DUST_BURROWER, 0.55f, 1.0f);
		registerExoMob(ModEntities.BASALT_STALKER, "basalt_stalker", ExoCreatureModel.RigType.BASALT_STALKER, 0.55f, 1.05f);
		registerExoMob(ModEntities.PYROCLAST_GOLEM, "pyroclast_golem", ExoCreatureModel.RigType.PYROCLAST_GOLEM, 0.7f, 1.15f);
		registerExoMob(ModEntities.ABYSSAL_LURKER, "abyssal_lurker", ExoCreatureModel.RigType.ABYSSAL_LURKER, 0.6f, 1.1f);
		registerExoMob(ModEntities.LUMINOUS_SEA_DRIFTER, "luminous_sea_drifter", ExoCreatureModel.RigType.LUMINOUS_SEA_DRIFTER, 0.6f, 1.15f);
		registerExoMob(ModEntities.CRYO_PHASE_WISP, "cryo_phase_wisp", ExoCreatureModel.RigType.CRYO_PHASE_WISP, 0.45f, 1.0f);
		registerExoMob(ModEntities.VOID_CRAWLER, "void_crawler", ExoCreatureModel.RigType.VOID_CRAWLER, 0.55f, 1.05f);
		registerExoMob(ModEntities.LUMINOUS_GRAZER, "luminous_grazer", ExoCreatureModel.RigType.LUMINOUS_GRAZER, 0.65f, 1.15f);
		registerExoMob(ModEntities.AETHER_MANTA, "aether_manta", ExoCreatureModel.RigType.AETHER_MANTA, 0.9f, 1.35f);
		registerExoMob(ModEntities.IGNIS_FOUNDRY_WARDEN, "ignis_foundry_warden", ExoCreatureModel.RigType.IGNIS_FOUNDRY_WARDEN, 1.0f, 1.35f);
		registerExoMob(ModEntities.CHARYBDIS_LEVIATHAN, "charybdis_leviathan", ExoCreatureModel.RigType.CHARYBDIS_LEVIATHAN, 1.1f, 1.45f);
		registerExoMob(ModEntities.ORPHEUS_SINGULARITY_SENTINEL, "orpheus_singularity_sentinel", ExoCreatureModel.RigType.ORPHEUS_SINGULARITY_SENTINEL, 0.95f, 1.4f);
		registerExoMob(ModEntities.EREBUS_ARK_COLOSSUS, "erebus_ark_colossus", ExoCreatureModel.RigType.EREBUS_ARK_COLOSSUS, 1.2f, 1.55f);
		registerExoMob(ModEntities.MARTIAN_DUST_LEVIATHAN, "martian_dust_leviathan", ExoCreatureModel.RigType.DUST_BURROWER, 1.35f, 2.25f);
	}

	private static <T extends net.minecraft.world.entity.Mob> void registerExoMob(
		net.minecraft.world.entity.EntityType<T> type,
		String id,
		ExoCreatureModel.RigType rigType,
		float shadowRadius,
		float scale
	) {
		var layer = ExoMobRenderer.layerFor(id);
		EntityModelLayerRegistry.registerModelLayer(layer, () -> ExoCreatureModel.createLayer(rigType));
		EntityRendererRegistry.register(type, ctx -> new ExoMobRenderer<>(ctx, layer, rigType, id, shadowRadius, scale));
	}

	private static void registerExoplanetRendering() {
		// All 4 planets orbit the SAME golden-white Erebus Singularity (~1.7x Gargantua majestic scale!); differences come from orbital distance & planet atmosphere!
		registerPlanetVisual(
			ExoplanetRoute.HEPHAESTUS_IV, "erebus_forge",
			new Vec3(0.32, 0.12, 0.05), false,
			new ErebusSkyRenderer.SkyAtmosphere(0x160704, 0x4E1B0B, 0x060202, 0x1A0805, 1.04f, 0.90f, 0.78f, 2.20f, -24.0f)
		);
		registerPlanetVisual(
			ExoplanetRoute.PELAGIA_9, "erebus_abyss",
			new Vec3(0.06, 0.19, 0.34), false,
			new ErebusSkyRenderer.SkyAtmosphere(0x061024, 0x153B5E, 0x02040C, 0x071426, 0.94f, 0.98f, 1.08f, 2.75f, -32.0f)
		);
		registerPlanetVisual(
			ExoplanetRoute.NYX_0, "erebus_void",
			new Vec3(0.03, 0.03, 0.06), true,
			new ErebusSkyRenderer.SkyAtmosphere(0x020206, 0x0A0B18, 0x010103, 0x04040C, 1.00f, 1.00f, 1.02f, 1.18f, -15.0f)
		);
		registerPlanetVisual(
			ExoplanetRoute.SANCTUARY, "erebus_sanctuary",
			new Vec3(0.45, 0.72, 0.78), false,
			new ErebusSkyRenderer.SkyAtmosphere(0x12325C, 0x529CB0, 0x050C1C, 0x102438, 1.02f, 1.00f, 0.96f, 1.32f, -18.0f)
		);
	}

	private static void registerPlanetVisual(
		ExoplanetRoute route,
		String effectsId,
		Vec3 fogColor,
		boolean permanentNight,
		ErebusSkyRenderer.SkyAtmosphere atmosphere
	) {
		ResourceKey<Level> dimKey = ResourceKey.create(Registries.DIMENSION, route.dimensionId());
		DimensionRenderingRegistry.registerDimensionEffects(
			GalacticPurpose.id(effectsId),
			new ErebusDimensionEffects(Float.NaN, fogColor, permanentNight)
		);
		DimensionRenderingRegistry.registerSkyRenderer(dimKey, new ErebusSkyRenderer(atmosphere));
	}
}
