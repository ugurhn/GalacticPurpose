package com.galacticpurpose.registry;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.climate.CollapsePhase;
import com.galacticpurpose.climate.OverworldHazardTicker;
import com.galacticpurpose.climate.SolarInstabilityCalculator;
import com.galacticpurpose.config.ModConfig;
import com.galacticpurpose.entity.AbyssalLurkerEntity;
import com.galacticpurpose.entity.AetherMantaEntity;
import com.galacticpurpose.entity.BossProgressionRules;
import com.galacticpurpose.entity.ExoHostileMobEntity;
import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.entity.LuminousGrazerEntity;
import com.galacticpurpose.entity.LuminousSeaDrifterEntity;
import com.galacticpurpose.entity.SingularityCollapseEntity;
import com.galacticpurpose.entity.StarshipSeatEntity;
import com.galacticpurpose.entity.TieredBossEntity;
import com.galacticpurpose.entity.WormholeDroneEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Registers all custom Galactic Purpose entities, mobs, tiered bosses, attributes, and spawn predicates.
 */
public final class ModEntities {
	public static final EntityType<SingularityCollapseEntity> SINGULARITY_COLLAPSE = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		GalacticPurpose.id("singularity_collapse"),
		EntityType.Builder.<SingularityCollapseEntity>of(SingularityCollapseEntity::new, MobCategory.MISC)
			.sized(2.4f, 2.4f)
			.fireImmune()
			.clientTrackingRange(12)
			.updateInterval(2)
			.build()
	);
	public static final EntityType<InterstellarShipEntity> INTERSTELLAR_SHIP = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		GalacticPurpose.id("interstellar_ship"),
		EntityType.Builder.<InterstellarShipEntity>of(InterstellarShipEntity::new, MobCategory.MISC)
			.sized(6.4f, 4.4f)
			.fireImmune()
			.clientTrackingRange(20)
			.updateInterval(1)
			.build()
	);
	public static final EntityType<StarshipSeatEntity> STARSHIP_SEAT = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		GalacticPurpose.id("starship_seat"),
		EntityType.Builder.<StarshipSeatEntity>of(StarshipSeatEntity::new, MobCategory.MISC)
			.sized(0.85f, 1.10f)
			.fireImmune()
			.clientTrackingRange(8)
			.updateInterval(5)
			.build()
	);
	public static final EntityType<WormholeDroneEntity> WORMHOLE_DRONE = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		GalacticPurpose.id("wormhole_drone"),
		EntityType.Builder.<WormholeDroneEntity>of(WormholeDroneEntity::new, MobCategory.MISC)
			.sized(0.95f, 0.85f)
			.fireImmune()
			.clientTrackingRange(12)
			.updateInterval(2)
			.build()
	);

	// === PLANETARY HOSTILE MOBS ===
	public static final EntityType<ExoHostileMobEntity> SOLAR_SCORCHER =
		registerHostile("solar_scorcher", 0.9f, 1.1f, ExoHostileMobEntity.Archetype.SOLAR_SCORCHER, true);
	public static final EntityType<ExoHostileMobEntity> DUST_BURROWER =
		registerHostile("dust_burrower", 1.1f, 0.7f, ExoHostileMobEntity.Archetype.DUST_BURROWER, true);
	public static final EntityType<ExoHostileMobEntity> BASALT_STALKER =
		registerHostile("basalt_stalker", 0.95f, 1.85f, ExoHostileMobEntity.Archetype.BASALT_STALKER, true);
	public static final EntityType<ExoHostileMobEntity> PYROCLAST_GOLEM =
		registerHostile("pyroclast_golem", 1.25f, 2.2f, ExoHostileMobEntity.Archetype.PYROCLAST_GOLEM, true);
	public static final EntityType<AbyssalLurkerEntity> ABYSSAL_LURKER = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		GalacticPurpose.id("abyssal_lurker"),
		EntityType.Builder.of(AbyssalLurkerEntity::new, MobCategory.MONSTER)
			.sized(1.1f, 0.9f)
			.clientTrackingRange(10)
			.build()
	);
	public static final EntityType<ExoHostileMobEntity> CRYO_PHASE_WISP =
		registerHostile("cryo_phase_wisp", 0.85f, 1.25f, ExoHostileMobEntity.Archetype.CRYO_PHASE_WISP, false);
	public static final EntityType<ExoHostileMobEntity> VOID_CRAWLER =
		registerHostile("void_crawler", 1.1f, 0.9f, ExoHostileMobEntity.Archetype.VOID_CRAWLER, false);

	// === PLANETARY PEACEFUL LIFEFORMS ===
	public static final EntityType<LuminousSeaDrifterEntity> LUMINOUS_SEA_DRIFTER = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		GalacticPurpose.id("luminous_sea_drifter"),
		EntityType.Builder.of(LuminousSeaDrifterEntity::new, MobCategory.WATER_CREATURE)
			.sized(1.1f, 1.3f)
			.clientTrackingRange(10)
			.build()
	);
	public static final EntityType<LuminousGrazerEntity> LUMINOUS_GRAZER = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		GalacticPurpose.id("luminous_grazer"),
		EntityType.Builder.of(LuminousGrazerEntity::new, MobCategory.CREATURE)
			.sized(1.15f, 2.35f)
			.clientTrackingRange(10)
			.build()
	);
	public static final EntityType<AetherMantaEntity> AETHER_MANTA = Registry.register(
		BuiltInRegistries.ENTITY_TYPE,
		GalacticPurpose.id("aether_manta"),
		EntityType.Builder.of(AetherMantaEntity::new, MobCategory.AMBIENT)
			.sized(1.9f, 0.65f)
			.clientTrackingRange(12)
			.build()
	);

	// === 4+1 TIERED BOSSES (MARS + 4 EREBUS WORLDS) ===
	public static final EntityType<TieredBossEntity> MARTIAN_DUST_LEVIATHAN =
		registerBoss("martian_dust_leviathan", 2.1f, 1.85f, BossProgressionRules.BossTier.MARTIAN_DUST_LEVIATHAN, true);
	public static final EntityType<TieredBossEntity> IGNIS_FOUNDRY_WARDEN =
		registerBoss("ignis_foundry_warden", 1.55f, 3.1f, BossProgressionRules.BossTier.IGNIS_FOUNDRY_WARDEN, true);
	public static final EntityType<TieredBossEntity> CHARYBDIS_LEVIATHAN =
		registerBoss("charybdis_leviathan", 1.9f, 1.45f, BossProgressionRules.BossTier.CHARYBDIS_LEVIATHAN, false);
	public static final EntityType<TieredBossEntity> ORPHEUS_SINGULARITY_SENTINEL =
		registerBoss("orpheus_singularity_sentinel", 1.6f, 2.75f, BossProgressionRules.BossTier.ORPHEUS_SINGULARITY_SENTINEL, true);
	public static final EntityType<TieredBossEntity> EREBUS_ARK_COLOSSUS =
		registerBoss("erebus_ark_colossus", 1.75f, 3.7f, BossProgressionRules.BossTier.EREBUS_ARK_COLOSSUS, true);

	private ModEntities() {
	}

	private static EntityType<ExoHostileMobEntity> registerHostile(
		String id,
		float width,
		float height,
		ExoHostileMobEntity.Archetype arch,
		boolean fireImmune
	) {
		EntityType.Builder<ExoHostileMobEntity> builder = EntityType.Builder
			.of(ExoHostileMobEntity::new, MobCategory.MONSTER)
			.sized(width, height)
			.clientTrackingRange(10);
		if (fireImmune) {
			builder.fireImmune();
		}
		EntityType<ExoHostileMobEntity> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, GalacticPurpose.id(id), builder.build());
		ExoHostileMobEntity.bindArchetype(type, arch);
		return type;
	}

	private static EntityType<TieredBossEntity> registerBoss(
		String id,
		float width,
		float height,
		BossProgressionRules.BossTier tier,
		boolean fireImmune
	) {
		EntityType.Builder<TieredBossEntity> builder = EntityType.Builder
			.of(TieredBossEntity::new, MobCategory.MONSTER)
			.sized(width, height)
			.clientTrackingRange(16);
		if (fireImmune) {
			builder.fireImmune();
		}
		EntityType<TieredBossEntity> type = Registry.register(BuiltInRegistries.ENTITY_TYPE, GalacticPurpose.id(id), builder.build());
		TieredBossEntity.bindTier(type, tier);
		return type;
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(SOLAR_SCORCHER, ExoHostileMobEntity.createAttributesFor(ExoHostileMobEntity.Archetype.SOLAR_SCORCHER));
		FabricDefaultAttributeRegistry.register(DUST_BURROWER, ExoHostileMobEntity.createAttributesFor(ExoHostileMobEntity.Archetype.DUST_BURROWER));
		FabricDefaultAttributeRegistry.register(BASALT_STALKER, ExoHostileMobEntity.createAttributesFor(ExoHostileMobEntity.Archetype.BASALT_STALKER));
		FabricDefaultAttributeRegistry.register(PYROCLAST_GOLEM, ExoHostileMobEntity.createAttributesFor(ExoHostileMobEntity.Archetype.PYROCLAST_GOLEM));
		FabricDefaultAttributeRegistry.register(ABYSSAL_LURKER, AbyssalLurkerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(CRYO_PHASE_WISP, ExoHostileMobEntity.createAttributesFor(ExoHostileMobEntity.Archetype.CRYO_PHASE_WISP));
		FabricDefaultAttributeRegistry.register(VOID_CRAWLER, ExoHostileMobEntity.createAttributesFor(ExoHostileMobEntity.Archetype.VOID_CRAWLER));

		FabricDefaultAttributeRegistry.register(LUMINOUS_SEA_DRIFTER, LuminousSeaDrifterEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(LUMINOUS_GRAZER, LuminousGrazerEntity.createAttributes());
		FabricDefaultAttributeRegistry.register(AETHER_MANTA, AetherMantaEntity.createAttributes());

		FabricDefaultAttributeRegistry.register(MARTIAN_DUST_LEVIATHAN, TieredBossEntity.createAttributesFor(BossProgressionRules.BossTier.MARTIAN_DUST_LEVIATHAN));
		FabricDefaultAttributeRegistry.register(IGNIS_FOUNDRY_WARDEN, TieredBossEntity.createAttributesFor(BossProgressionRules.BossTier.IGNIS_FOUNDRY_WARDEN));
		FabricDefaultAttributeRegistry.register(CHARYBDIS_LEVIATHAN, TieredBossEntity.createAttributesFor(BossProgressionRules.BossTier.CHARYBDIS_LEVIATHAN));
		FabricDefaultAttributeRegistry.register(ORPHEUS_SINGULARITY_SENTINEL, TieredBossEntity.createAttributesFor(BossProgressionRules.BossTier.ORPHEUS_SINGULARITY_SENTINEL));
		FabricDefaultAttributeRegistry.register(EREBUS_ARK_COLOSSUS, TieredBossEntity.createAttributesFor(BossProgressionRules.BossTier.EREBUS_ARK_COLOSSUS));

		SpawnPlacements.register(
			SOLAR_SCORCHER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
			(type, level, spawnType, pos, rand) -> {
				var server = level.getLevel().getServer();
				if (server != null && !com.galacticpurpose.stellar.StellarEngineeringState.get(server).stage().isDyingSunPresent()) {
					return false;
				}
				long day = level.getLevelData().getDayTime() / 24000L;
				CollapsePhase phase = SolarInstabilityCalculator.determinePhase(day, ModConfig.get());
				return (phase == CollapsePhase.CRITICAL || phase == CollapsePhase.TERMINAL)
					&& OverworldHazardTicker.isExposedToSky(level.getLevel(), pos)
					&& level.getBlockState(pos.below()).isSolid();
			}
		);
		registerSolidGroundSpawn(DUST_BURROWER);
		registerSolidGroundSpawn(BASALT_STALKER);
		registerSolidGroundSpawn(PYROCLAST_GOLEM);
		registerSolidGroundSpawn(CRYO_PHASE_WISP);
		registerSolidGroundSpawn(VOID_CRAWLER);
		registerSolidGroundSpawn(LUMINOUS_GRAZER);

		SpawnPlacements.register(
			ABYSSAL_LURKER, SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR,
			(type, level, spawnType, pos, rand) -> level.getFluidState(pos).is(FluidTags.WATER) && pos.getY() <= 90
		);
		SpawnPlacements.register(
			LUMINOUS_SEA_DRIFTER, SpawnPlacementTypes.IN_WATER, Heightmap.Types.OCEAN_FLOOR,
			(type, level, spawnType, pos, rand) -> level.getFluidState(pos).is(FluidTags.WATER)
		);
		SpawnPlacements.register(
			AETHER_MANTA, SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
			(type, level, spawnType, pos, rand) -> level.isEmptyBlock(pos)
		);
	}

	private static <T extends Mob> void registerSolidGroundSpawn(EntityType<T> type) {
		SpawnPlacements.register(
			type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
			(t, level, spawnType, pos, rand) -> level.getBlockState(pos.below()).isSolid()
		);
	}
}
