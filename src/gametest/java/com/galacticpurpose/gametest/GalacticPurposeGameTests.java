package com.galacticpurpose.gametest;

import com.galacticpurpose.GalacticPurpose;
import com.galacticpurpose.block.AetherReactorCoreBlock;
import com.galacticpurpose.block.AetherReactorCoreBlockEntity;
import com.galacticpurpose.block.BioDistillerBlock;
import com.galacticpurpose.block.BioDistillerBlockEntity;
import com.galacticpurpose.block.DeepSpaceTelescopeBlockEntity;
import com.galacticpurpose.block.NutriSynthesizerBlock;
import com.galacticpurpose.block.NutriSynthesizerBlockEntity;
import com.galacticpurpose.block.SolarFluxGeneratorBlockEntity;
import com.galacticpurpose.block.SuitChargerBlockEntity;
import com.galacticpurpose.block.TerraformingMachineBlock;
import com.galacticpurpose.block.TerraformingMachineBlockEntity;
import com.galacticpurpose.block.WormholeCoreBlock;
import com.galacticpurpose.block.WormholeCoreBlockEntity;
import com.galacticpurpose.block.WormholeEnergyInjectorBlockEntity;
import com.galacticpurpose.climate.ClimateSnapshot;
import com.galacticpurpose.climate.CollapsePhase;
import com.galacticpurpose.climate.OverworldHazardTicker;
import com.galacticpurpose.climate.SolarInstabilityCalculator;
import com.galacticpurpose.codex.MissionCodexGrantState;
import com.galacticpurpose.command.GalacticPurposeCommands;
import com.galacticpurpose.compat.SpaceCompatManager;
import com.galacticpurpose.config.ModConfig;
import com.galacticpurpose.entity.BossProgressionRules;
import com.galacticpurpose.entity.InterstellarShipEntity;
import com.galacticpurpose.entity.SingularityCollapseEntity;
import com.galacticpurpose.entity.TieredBossEntity;
import com.galacticpurpose.exoplanet.ExoplanetGravityCalculator;
import com.galacticpurpose.exoplanet.ExoplanetHazardCalculator;
import com.galacticpurpose.exoplanet.ExoplanetLandmarkBuilder;
import com.galacticpurpose.ship.OrbitalShipCabinBuilder;
import com.galacticpurpose.ship.OrbitalTransitManager;
import com.galacticpurpose.ship.StarshipLandingCalculator;
import com.galacticpurpose.wormhole.WormholeLinkCalculator;
import com.galacticpurpose.wormhole.WormholeLinkRegistry;
import com.galacticpurpose.exoplanet.ExoplanetHazardSnapshot;
import com.galacticpurpose.exoplanet.ExoplanetHazardTicker;
import com.galacticpurpose.food.ExoNutritionRules;
import com.galacticpurpose.food.ExoNutritionTicker;
import com.galacticpurpose.item.ArkEnergyCellItem;
import com.galacticpurpose.item.LeadArmorItem;
import com.galacticpurpose.item.LeadEnergyCellItem;
import com.galacticpurpose.item.PressureArmorItem;
import com.galacticpurpose.item.StructureAssemblerItem;
import com.galacticpurpose.item.SuitEnergyHelper;
import com.galacticpurpose.item.ThermalArmorItem;
import com.galacticpurpose.reactor.AetherReactorValidator;
import com.galacticpurpose.registry.ModBlocks;
import com.galacticpurpose.registry.ModEntities;
import com.galacticpurpose.registry.ModItems;
import com.galacticpurpose.terraforming.MarsProgressSnapshot;
import com.galacticpurpose.terraforming.MarsTerraformingCalculator;
import com.galacticpurpose.terraforming.MarsTerraformingState;
import com.galacticpurpose.terraforming.MarsWorldTerraformer;
import com.galacticpurpose.terraforming.RadiationShelterChecker;
import com.galacticpurpose.terraforming.SolarStormPhase;
import com.galacticpurpose.wormhole.ExoplanetRoute;
import com.galacticpurpose.wormhole.WormholeAssemblerCalculator;
import com.galacticpurpose.wormhole.WormholeMultiblockValidator;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import com.galacticpurpose.wormhole.WormholeState;
import com.galacticpurpose.wormhole.WormholeTier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.base.SimpleEnergyItem;

/**
 * In-engine Minecraft 1.21.1 server GameTests verifying machines, world terraforming, bunkers, armor, and sky checks.
 */
public class GalacticPurposeGameTests implements FabricGameTest {

	@GameTest(template = EMPTY_STRUCTURE, batch = "mars_heater", timeoutTicks = 100)
	public void thermalHeaterConsumesCellAndRaisesMarsHeat(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ModConfig.get().setMarsTerraformingTestMode(true);
		MarsTerraformingState state = MarsTerraformingState.get(level);
		state.activateRedGiant(level, false);
		state.setPercents(0.0f, 0.0f, 0.0f);

		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, ModBlocks.THERMAL_HEATER);

		TerraformingMachineBlockEntity be = helper.getBlockEntity(pos);
		be.setItem(0, new ItemStack(ModItems.CREATIVE_ENERGY_CELL));

		helper.runAfterDelay(25, () -> {
			helper.assertBlockProperty(pos, TerraformingMachineBlock.LIT, true);
			helper.assertTrue(be.energyStorage().getAmount() > 0L, "Expected machine to draw energy from cell");
			helper.assertTrue(state.snapshot().heatPoints() > 0.0, "Expected Mars Heat to increase");
			ModConfig.get().setMarsTerraformingTestMode(false);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "mars_flora", timeoutTicks = 100)
	public void floraOxygenatorRespectsHeatAndPressurePrerequisites(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ModConfig.get().setMarsTerraformingTestMode(true);
		MarsTerraformingState state = MarsTerraformingState.get(level);
		state.activateRedGiant(level, false);
		state.setPercents(0.0f, 0.0f, 0.0f);

		BlockPos pos = new BlockPos(2, 2, 2);
		helper.setBlock(pos, ModBlocks.FLORA_OXYGENATOR);

		TerraformingMachineBlockEntity be = helper.getBlockEntity(pos);
		be.setItem(0, new ItemStack(ModItems.CREATIVE_ENERGY_CELL));

		helper.runAfterDelay(10, () -> {
			helper.assertBlockProperty(pos, TerraformingMachineBlock.LIT, false);
			helper.assertTrue(state.snapshot().oxygenPoints() == 0.0, "Oxygen should stay 0 when Mars is frozen");

			state.setPercents(20.0f, 15.0f, 0.0f);
			helper.runAfterDelay(25, () -> {
				helper.assertBlockProperty(pos, TerraformingMachineBlock.LIT, true);
				helper.assertTrue(state.snapshot().oxygenPoints() > 0.0, "Oxygen should increase once warm");
				ModConfig.get().setMarsTerraformingTestMode(false);
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "bunker", timeoutTicks = 100)
	public void leadBunkerAndLeadSuitProvideRadiationShielding(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();

		BlockPos exposed = new BlockPos(1, 2, 1);
		helper.setBlock(exposed.below(), Blocks.STONE);
		helper.assertFalse(
			RadiationShelterChecker.isPositionShielded(level, helper.absolutePos(exposed)),
			"Open sky position should not be radiation-shielded"
		);

		for (int dx = 4; dx <= 6; dx++) {
			for (int dz = 4; dz <= 6; dz++) {
				helper.setBlock(dx, 1, dz, ModBlocks.LEAD_CONCRETE);
				helper.setBlock(dx, 3, dz, ModBlocks.LEAD_CONCRETE);
				if (dx == 4 || dx == 6 || dz == 4 || dz == 6) {
					helper.setBlock(dx, 2, dz, (dx == 5 && dz == 4) ? ModBlocks.LEADED_GLASS : ModBlocks.LEAD_CONCRETE);
				}
			}
		}

		BlockPos insideBunker = new BlockPos(5, 2, 5);
		helper.assertTrue(
			RadiationShelterChecker.isPositionShielded(level, helper.absolutePos(insideBunker)),
			"Enclosed Lead-Concrete + Leaded Glass bunker should shield radiation"
		);

		Player mockPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
		helper.assertFalse(LeadArmorItem.hasFullSuit(mockPlayer), "Bare player should not have full lead suit");
		mockPlayer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.LEAD_HELMET));
		mockPlayer.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.LEAD_CHESTPLATE));
		mockPlayer.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.LEAD_LEGGINGS));
		mockPlayer.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.LEAD_BOOTS));
		helper.assertTrue(LeadArmorItem.hasFullSuit(mockPlayer), "Equipped player should have full lead suit");

		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "world_terraformer", skyAccess = true, timeoutTicks = 100)
	public void marsWorldTerraformerMeltsIceAndGrowsGrass(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos icePos = new BlockPos(2, 2, 2);
		BlockPos sandPos = new BlockPos(4, 2, 4);
		helper.setBlock(icePos.below(), Blocks.STONE);
		helper.setBlock(icePos, Blocks.ICE);
		helper.setBlock(sandPos.below(), Blocks.STONE);
		helper.setBlock(sandPos, Blocks.RED_SAND);
		helper.setBlock(sandPos.above(), Blocks.AIR);

		helper.runAfterDelay(2, () -> {
			MarsProgressSnapshot floraSnap = MarsTerraformingCalculator.snapshot(5000, 4500, 3000);
			helper.assertTrue(floraSnap.liquidWaterReady() && floraSnap.floraReady(), "Expected water and flora readiness");

			boolean melted = MarsWorldTerraformer.tryTransformAt(level, helper.absolutePos(icePos), floraSnap, level.random);
			boolean grassed = MarsWorldTerraformer.tryTransformAt(level, helper.absolutePos(sandPos.above()), floraSnap, level.random);

			helper.assertTrue(melted, "Expected ice block to melt");
			helper.assertTrue(grassed, "Expected red sand column to grass (topEmpty="
				+ level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, helper.absolutePos(sandPos.above()))
				+ ", sandAbs=" + helper.absolutePos(sandPos) + ")");
			helper.assertBlockPresent(Blocks.WATER, icePos);
			helper.assertBlockPresent(Blocks.GRASS_BLOCK, sandPos);

			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "overworld_collapse", skyAccess = true, timeoutTicks = 100)
	public void overworldSkyAccessDifferentiatesExposedVsShelteredClimate(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos openPos = new BlockPos(1, 2, 1);
		BlockPos shelteredPos = new BlockPos(5, 2, 5);

		helper.setBlock(openPos.below(), Blocks.STONE);
		helper.setBlock(shelteredPos.below(), Blocks.STONE);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				helper.setBlock(shelteredPos.offset(dx, 2, dz), Blocks.STONE);
			}
		}

		helper.runAfterDelay(2, () -> {
			boolean openExposed = OverworldHazardTicker.isExposedToSky(level, helper.absolutePos(openPos));
			boolean roofExposed = OverworldHazardTicker.isExposedToSky(level, helper.absolutePos(shelteredPos));

			helper.assertTrue(openExposed, "Open air block should see sky");
			helper.assertFalse(roofExposed, "Block beneath 3x3 stone roof should be sheltered");

			ClimateSnapshot exposedDay40 = SolarInstabilityCalculator.evaluate(
				40, 6000L, openExposed, false, false, ModConfig.get()
			);
			ClimateSnapshot shelteredDay40 = SolarInstabilityCalculator.evaluate(
				40, 6000L, roofExposed, false, false, ModConfig.get()
			);

			helper.assertTrue(exposedDay40.phase() == CollapsePhase.CRITICAL, "Day 40 should be CRITICAL");
			helper.assertTrue(exposedDay40.heatDamage() > 0.0f, "Exposed player should take solar heat damage");
			helper.assertTrue(shelteredDay40.heatDamage() == 0.0f, "Sheltered player should take zero damage");

			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "bio_distiller", timeoutTicks = 150)
	public void bioDistillerRefinesEssenceIntoExoticBioFuel(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 2, 1);
		helper.setBlock(pos, ModBlocks.BIO_DISTILLER);

		BioDistillerBlockEntity be = helper.getBlockEntity(pos);
		be.setItem(0, new ItemStack(ModItems.CREATIVE_ENERGY_CELL));
		be.setItem(1, new ItemStack(ModItems.MARS_BIO_ESSENCE, 2));

		helper.runAfterDelay(10, () -> {
			helper.assertBlockProperty(pos, BioDistillerBlock.LIT, true);
			helper.runAfterDelay(100, () -> {
				helper.assertTrue(be.getItem(1).isEmpty(), "Expected 2x Mars Bio-Essence to be consumed");
				ItemStack output = be.getItem(2);
				helper.assertTrue(
					output.is(ModItems.EXOTIC_BIO_FUEL) && output.getCount() == 1,
					"Expected 1x Exotic Bio-Fuel in output slot"
				);
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "telescope", skyAccess = true, timeoutTicks = 160)
	public void deepSpaceTelescopeRequiresOpenMarsSkyAndScansCoordinateCard(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ModConfig.get().setMarsTerraformingTestMode(true);

		BlockPos blockedPos = new BlockPos(1, 2, 1);
		BlockPos openPos = new BlockPos(4, 2, 4);
		helper.setBlock(blockedPos.below(), Blocks.STONE);
		helper.setBlock(blockedPos, ModBlocks.DEEP_SPACE_TELESCOPE);
		helper.setBlock(blockedPos.above(2), Blocks.STONE);

		helper.setBlock(openPos.below(), Blocks.STONE);
		helper.setBlock(openPos, ModBlocks.DEEP_SPACE_TELESCOPE);

		Player mockPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
		DeepSpaceTelescopeBlockEntity blockedBe = helper.getBlockEntity(blockedPos);
		DeepSpaceTelescopeBlockEntity openBe = helper.getBlockEntity(openPos);

		helper.runAfterDelay(5, () -> {
			EnergyStorage blockedEnergy = EnergyStorage.SIDED.find(level, helper.absolutePos(blockedPos), null);
			EnergyStorage openEnergy = EnergyStorage.SIDED.find(level, helper.absolutePos(openPos), null);
			helper.assertTrue(blockedEnergy != null && openEnergy != null, "Expected telescope EnergyStorage");
			try (Transaction tx = Transaction.openOuter()) {
				blockedEnergy.insert(10_000L, tx);
				openEnergy.insert(10_000L, tx);
				tx.commit();
			}

			blockedBe.tryStartScan(mockPlayer);
			helper.assertFalse(blockedBe.isScanning(), "Blocked telescope sky should prevent scan start");

			helper.assertTrue(
				OverworldHazardTicker.isExposedToSky(level, helper.absolutePos(openPos).above()),
				"Open telescope position should see sky (canSeeSkyAbove="
					+ level.canSeeSky(helper.absolutePos(openPos).above()) + ")"
			);
			openBe.handleMenuButton(mockPlayer, 0); // Select Hephaestus-IV on Star Chart UI
			openBe.handleMenuButton(mockPlayer, 3); // Start scan button
			helper.assertTrue(openBe.isScanning(), "Expected telescope scan to start under open Mars sky");

			helper.runAfterDelay(85, () -> {
				helper.assertTrue(
					openBe.getItem(2).is(ModItems.forCoordinateCard(ExoplanetRoute.HEPHAESTUS_IV)),
					"Expected Hephaestus-IV Coordinate Card in Telescope output slot"
				);
				openBe.handleInteract(mockPlayer);
				helper.assertTrue(
					mockPlayer.getInventory().countItem(ModItems.forCoordinateCard(ExoplanetRoute.HEPHAESTUS_IV)) == 1,
					"Expected player to receive Coordinate Card after collecting"
				);
				ModConfig.get().setMarsTerraformingTestMode(false);
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "wormhole_core", skyAccess = true, timeoutTicks = 1200)
	public void wormholeMultiblockValidatesAndChargesToOpenPortal(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos corePos = new BlockPos(4, 5, 4);
		BlockPos injectorPos = corePos.offset(0, -3, 0);

		helper.setBlock(corePos, ModBlocks.WORMHOLE_CORE);
		helper.assertFalse(
			WormholeMultiblockValidator.validate(level, helper.absolutePos(corePos)).valid(),
			"Isolated Wormhole Core should fail multiblock validation"
		);

		buildWormholeFrame(helper, corePos);

		helper.assertTrue(
			WormholeMultiblockValidator.validate(level, helper.absolutePos(corePos)).valid(),
			"Completed 7x4x7 Wormhole Stabilizer should pass multiblock validation"
		);

		WormholeCoreBlockEntity core = helper.getBlockEntity(corePos);
		EnergyStorage injectorEnergy = EnergyStorage.SIDED.find(level, helper.absolutePos(injectorPos), null);
		helper.assertTrue(injectorEnergy != null, "Expected EnergyStorage proxy on Wormhole Injector");
		try (Transaction tx = Transaction.openOuter()) {
			long inserted = injectorEnergy.insert(20_000L, tx);
			tx.commit();
			helper.assertTrue(inserted == 20_000L, "Expected Injector proxy to insert energy into Core");
		}
		helper.assertTrue(
			core.energyStorage().getAmount() == 20_000L,
			"Expected Core energy storage to reflect Injector insertion"
		);

		core.setItem(0, new ItemStack(ModItems.forCoordinateCard(ExoplanetRoute.HEPHAESTUS_IV)));
		core.setItem(1, new ItemStack(ModItems.EXOTIC_BIO_FUEL, 8));
		core.setItem(2, new ItemStack(Items.BLUE_ICE, 8));
		core.setItem(3, new ItemStack(ModItems.CREATIVE_ENERGY_CELL));

		// Ignite Wormhole Core (button 0)
		core.handleMenuButton(null, 0);

		helper.runAfterDelay(25, () -> {
			helper.assertTrue(
				core.wormholeState() == WormholeState.CHARGING,
				"Expected Wormhole Core to enter CHARGING state"
			);
			helper.assertBlockProperty(corePos, WormholeCoreBlock.STAGE, 1);

			helper.runAfterDelay(1050, () -> {
				helper.assertTrue(
					core.wormholeState() == WormholeState.OPEN,
					"Expected Wormhole Core to finish charging to OPEN, was " + core.wormholeState()
				);
				helper.assertBlockProperty(corePos, WormholeCoreBlock.STAGE, 2);
				helper.assertBlockPresent(ModBlocks.WORMHOLE_PORTAL, corePos.below());
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "exoplanet_dims", timeoutTicks = 120)
	public void exoplanetDimensionsAndFeaturesLoadFromDatapack(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		for (ExoplanetRoute route : ExoplanetRoute.values()) {
			ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, route.dimensionId());
			ServerLevel exoLevel = server.getLevel(key);
			helper.assertTrue(exoLevel != null, "Expected exoplanet dimension loaded: " + route.dimensionId());
			exoLevel.getChunk(0, 0);
		}
		ServerLevel pelagia = server.getLevel(ResourceKey.create(Registries.DIMENSION, ExoplanetRoute.PELAGIA_9.dimensionId()));
		helper.assertTrue(pelagia != null && pelagia.getBlockState(new BlockPos(0, 100, 0)).is(Blocks.WATER),
			"Expected Pelagia-9 deep ocean water at y=100");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "wormhole_quantum", skyAccess = true, timeoutTicks = 120)
	public void quantumCoreResonanceUnlocksSanctuaryOnWormholeCore(GameTestHelper helper) {
		BlockPos corePos = new BlockPos(4, 5, 4);
		helper.setBlock(corePos, ModBlocks.WORMHOLE_CORE);
		buildWormholeFrame(helper, corePos);

		WormholeCoreBlockEntity core = helper.getBlockEntity(corePos);
		core.setItem(0, new ItemStack(ModItems.forCoordinateCard(ExoplanetRoute.SANCTUARY)));
		core.setItem(1, new ItemStack(ModItems.EXOTIC_BIO_FUEL, 4));
		core.setItem(3, new ItemStack(ModItems.CREATIVE_ENERGY_CELL));

		core.handleMenuButton(null, 0);
		helper.assertTrue(
			core.wormholeState() == WormholeState.IDLE && !core.isQuantumUpgraded(),
			"Sanctuary route must stay locked before Quantum Core resonance"
		);

		boolean upgraded = core.tryUpgradeWithQuantumCore(null, new ItemStack(ModItems.QUANTUM_CORE));
		helper.assertTrue(upgraded && core.isQuantumUpgraded(), "Expected Quantum Core upgrade to succeed");

		core.handleMenuButton(null, 0);
		helper.assertTrue(
			core.wormholeState() == WormholeState.CHARGING,
			"Expected Sanctuary ignition to begin charging after Quantum Core upgrade"
		);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "situational_suits", timeoutTicks = 80)
	public void situationalThermalAndPressureSuitsProtectRespectiveHazards(GameTestHelper helper) {
		Player mockPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
		helper.assertFalse(ThermalArmorItem.hasFullSuit(mockPlayer), "Bare player should not have thermal suit");
		helper.assertFalse(PressureArmorItem.hasFullSuit(mockPlayer), "Bare player should not have pressure suit");
		helper.assertFalse(SpaceCompatManager.get().hasThermalShield(mockPlayer), "Bare player should lack thermal shield");

		mockPlayer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.THERMAL_HELMET));
		mockPlayer.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.THERMAL_CHESTPLATE));
		mockPlayer.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.THERMAL_LEGGINGS));
		mockPlayer.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.THERMAL_BOOTS));

		helper.assertTrue(ThermalArmorItem.hasFullSuit(mockPlayer), "Expected full Thermal Suit");
		helper.assertTrue(SpaceCompatManager.get().hasThermalShield(mockPlayer),
			"Expected SpaceCompat thermal shield integration");

		ExoplanetHazardSnapshot pelagiaInThermal = ExoplanetHazardCalculator.evaluate(
			ExoplanetRoute.PELAGIA_9.dimensionId(),
			40,
			false,
			true,
			ThermalArmorItem.hasFullSuit(mockPlayer),
			PressureArmorItem.hasFullSuit(mockPlayer)
		);
		helper.assertTrue(pelagiaInThermal != null && pelagiaInThermal.hazardous() && pelagiaInThermal.pressureDamage() > 0.0f,
			"Anti-God-Mode check: Thermal Suit must NOT block deep Pelagia pressure");

		mockPlayer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.PRESSURE_HELMET));
		mockPlayer.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.PRESSURE_CHESTPLATE));
		mockPlayer.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.PRESSURE_LEGGINGS));
		mockPlayer.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.PRESSURE_BOOTS));

		helper.assertTrue(PressureArmorItem.hasFullSuit(mockPlayer), "Expected full Pressure Suit");
		helper.assertFalse(ThermalArmorItem.hasFullSuit(mockPlayer), "Switching suits should unset thermal shield");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "exoplanet_gravity", timeoutTicks = 60)
	public void exoplanetGravityChangesWithErebusOrbitalPosition(GameTestHelper helper) {
		Player mockPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
		double baseGravity = mockPlayer.getAttributeValue(Attributes.GRAVITY);
		double baseSafeFall = mockPlayer.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);

		ExoplanetGravityCalculator.GravityReading zenith =
			ExoplanetGravityCalculator.evaluate(ExoplanetRoute.HEPHAESTUS_IV, 6000L);
		ExoplanetGravityCalculator.GravityReading horizon =
			ExoplanetGravityCalculator.evaluate(ExoplanetRoute.HEPHAESTUS_IV, 0L);
		ExoplanetGravityCalculator.GravityReading nyx =
			ExoplanetGravityCalculator.evaluate(ExoplanetRoute.NYX_0, 6000L);

		ExoplanetHazardTicker.applyExoplanetGravity(mockPlayer, zenith.effectiveG());
		double zenithGravity = mockPlayer.getAttributeValue(Attributes.GRAVITY);

		ExoplanetHazardTicker.applyExoplanetGravity(mockPlayer, horizon.effectiveG());
		double horizonGravity = mockPlayer.getAttributeValue(Attributes.GRAVITY);

		helper.assertTrue(
			horizonGravity > zenithGravity && zenithGravity > baseGravity,
			"Expected Hephaestus horizon quadrature gravity > zenith tidal-bulge gravity > Overworld 1.0g"
		);

		ExoplanetHazardTicker.applyExoplanetGravity(mockPlayer, nyx.effectiveG());
		double nyxGravity = mockPlayer.getAttributeValue(Attributes.GRAVITY);
		double nyxSafeFall = mockPlayer.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);
		helper.assertTrue(nyxGravity < baseGravity * 0.6, "Expected low gravity on Nyx-0");
		helper.assertTrue(nyxSafeFall > baseSafeFall + 2.0, "Expected increased safe fall distance in low gravity");

		ExoplanetHazardTicker.clearExoplanetGravity(mockPlayer);
		helper.assertTrue(
			Math.abs(mockPlayer.getAttributeValue(Attributes.GRAVITY) - baseGravity) < 0.0001,
			"Expected gravity attribute to reset to Overworld baseline after leaving exoplanets"
		);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "singularity_collapse", skyAccess = true, timeoutTicks = 580)
	public void wormholePresetsAndSingularityCollapseAscendRipAndDetonate(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos corePos = new BlockPos(4, 5, 4);
		buildWormholeFrame(helper, corePos);

		WormholeCoreBlockEntity core = helper.getBlockEntity(corePos);
		core.configureStablePreset(level, ExoplanetRoute.PELAGIA_9, WormholeTier.PERSONAL);
		helper.assertTrue(core.wormholeState() == WormholeState.OPEN, "Stable preset must be OPEN");
		helper.assertBlockPresent(ModBlocks.WORMHOLE_PORTAL, corePos.below());

		core.configureUnstablePreset(level, WormholeTier.PERSONAL);
		helper.assertTrue(
			core.wormholeState() == WormholeState.UNSTABLE && core.tempCelsius() >= 8_600.0f,
			"Unstable preset must start critical UNSTABLE"
		);

		// Verify Quench (Kill Power, button 1) succeeds BEFORE Point of No Return (8650C < 9300C, structure intact)
		core.handleMenuButton(null, 1);
		helper.assertTrue(
			core.wormholeState() == WormholeState.SHUTTING_DOWN,
			"Quench button must switch UNSTABLE reactor to SHUTTING_DOWN before Point of No Return"
		);

		// Verify Point of No Return lockout: if a stabilizer is broken on a hot reactor, Quench is refused!
		core.configureUnstablePreset(level, WormholeTier.PERSONAL);
		helper.setBlock(corePos.offset(3, 0, 0), Blocks.AIR);
		helper.assertFalse(
			WormholeMultiblockValidator.isStabilizerSideIntact(level, helper.absolutePos(corePos), WormholeTier.PERSONAL, net.minecraft.core.Direction.EAST),
			"Broken East stabilizer must immediately cut East beam validation"
		);
		core.handleMenuButton(null, 1);
		helper.assertTrue(
			core.wormholeState() == WormholeState.UNSTABLE,
			"Point of No Return must lock out Quench when stabilizers are breached at high temperature"
		);
		helper.setBlock(corePos, Blocks.AIR);

		// Populate dense cobblestone ring around base so surface-peel vortex rips & progressive shockwave carves it
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				helper.setBlock(corePos.offset(dx, -4, dz), Blocks.COBBLESTONE);
			}
		}

		Vec3 startPos = Vec3.atCenterOf(helper.absolutePos(corePos));
		SingularityCollapseEntity collapse = SingularityCollapseEntity.spawnCustom(level, startPos, 1.5f, 10);

		helper.runAfterDelay(60, () -> {
			helper.assertTrue(collapse.isAlive(), "Collapse entity must stay alive during sky ascent");
			helper.assertTrue(
				collapse.getY() > startPos.y + 10.0,
				"Expected singularity to ascend smoothly into sky, deltaY=" + (collapse.getY() - startPos.y)
			);
			helper.assertTrue(
				collapse.visualCoreRadius(0.0f) > 2.5f,
				"Expected singularity core to grow dramatically (2.5x+) during ascent"
			);

			helper.runAfterDelay(100, () -> {
				AABB searchBox = collapse.getBoundingBox().inflate(55.0);
				int fallingCount = level.getEntitiesOfClass(FallingBlockEntity.class, searchBox).size();
				helper.assertTrue(
					fallingCount > 0 || collapse.absorbedBlocks() > 0,
					"Expected singularity surface-peel vortex to rip/absorb blocks (falling="
						+ fallingCount + ", absorbed=" + collapse.absorbedBlocks() + ")"
				);

				helper.runAfterDelay(175, () -> {
					helper.assertTrue(
						collapse.isDetonating() && collapse.shockwaveRadius(0.0f) > 4.0f,
						"Expected active expanding Draconic-style shockwave phase at tick ~335"
					);

					helper.runAfterDelay(175, () -> {
						helper.assertFalse(collapse.isAlive(), "Expected shockwave entity to complete & discard by tick 495");
						helper.succeed();
					});
				});
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "colossal_wormhole", skyAccess = true, timeoutTicks = 120)
	public void colossalShipScaleWormholeMultiblockAndOrbitCommandWork(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();

		// 1. Verify Colossal 45x41x45 Open-Sky Octagonal Observatory (4x 3x3 = 36 Stabilizers + Injector at -21)
		BlockPos coreAbs = helper.absolutePos(new BlockPos(4, 26, 4));
		WormholeMultiblockValidator.buildStructure(level, coreAbs, WormholeTier.COLOSSAL);

		WormholeMultiblockValidator.ValidationResult validation = WormholeMultiblockValidator.validate(level, coreAbs);
		helper.assertTrue(
			validation.valid() && validation.tier() == WormholeTier.COLOSSAL,
			"Expected valid COLOSSAL 45x41x45 Wormhole Observatory, missing="
				+ validation.expectedBlockKey() + " at " + validation.missingOffset()
		);

		WormholeCoreBlockEntity core = (WormholeCoreBlockEntity) level.getBlockEntity(coreAbs);
		WormholeEnergyInjectorBlockEntity injector =
			(WormholeEnergyInjectorBlockEntity) level.getBlockEntity(coreAbs.below(WormholeTier.COLOSSAL.injectorDrop()));
		helper.assertTrue(core != null && injector != null, "Expected Colossal Core and ground-floor Injector BEs");
		helper.assertTrue(injector.findConnectedCore() == core, "Floor Injector 21 blocks below must link to Colossal Core");

		core.configureStablePreset(level, ExoplanetRoute.HEPHAESTUS_IV, WormholeTier.COLOSSAL);
		helper.assertTrue(
			core.activeTier() == WormholeTier.COLOSSAL && core.wormholeState() == WormholeState.OPEN,
			"Expected open COLOSSAL preset"
		);
		helper.assertTrue(
			level.getBlockState(coreAbs.below(WormholeTier.COLOSSAL.portalDrop())).is(ModBlocks.WORMHOLE_PORTAL),
			"Expected Colossal 11x11 ship gateway portal at y = core - 13"
		);

		// Verify player standing at the Floor Energy Injector 21 blocks below can keep the Colossal GUI open!
		Player deckPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
		BlockPos injectorPos = coreAbs.below(WormholeTier.COLOSSAL.injectorDrop());
		deckPlayer.setPos(injectorPos.getX() + 0.5, injectorPos.getY() + 1.0, injectorPos.getZ() + 0.5);
		helper.assertTrue(
			core.stillValid(deckPlayer),
			"Player standing at Colossal Floor Injector (21 blocks below core) must pass stillValid() to open GUI"
		);

		// Verify breaking 1 pylon on the East 3x3 array immediately cuts the East beam status
		helper.assertTrue(
			WormholeMultiblockValidator.isStabilizerSideIntact(level, coreAbs, WormholeTier.COLOSSAL, net.minecraft.core.Direction.EAST),
			"Expected intact East 3x3 stabilizer wall"
		);
		level.setBlock(coreAbs.offset(WormholeTier.COLOSSAL.stabilizerDistance(), 0, 0), Blocks.AIR.defaultBlockState(), 3);
		helper.assertFalse(
			WormholeMultiblockValidator.isStabilizerSideIntact(level, coreAbs, WormholeTier.COLOSSAL, net.minecraft.core.Direction.EAST),
			"Expected broken East 3x3 stabilizer wall to cut beam immediately"
		);

		// 2. Verify /galacticpurpose orbit updates Overworld PrimaryLevelData so exoplanets actually change dayTime!
		ServerLevel hephaestus = server.getLevel(
			ResourceKey.create(Registries.DIMENSION, ExoplanetRoute.HEPHAESTUS_IV.dimensionId())
		);
		helper.assertTrue(hephaestus != null, "Expected Hephaestus-IV dimension loaded");

		GalacticPurposeCommands.setServerOrbitalTime(server, 6000L);
		helper.assertTrue(
			Math.floorMod(hephaestus.getDayTime(), 24000L) == 6000L,
			"Expected Hephaestus-IV dayTime to snap immediately to zenith (6000)"
		);

		GalacticPurposeCommands.setServerOrbitalTime(server, 18000L);
		helper.assertTrue(
			Math.floorMod(hephaestus.getDayTime(), 24000L) == 18000L,
			"Expected Hephaestus-IV dayTime to snap immediately to nadir (18000)"
		);

		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "solar_energy_compat", skyAccess = true, timeoutTicks = 100)
	public void solarFluxGeneratorPowersMachinesAndLeadEnergyCellAndItemStorageWork(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		level.getServer().overworld().setDayTime(6000L); // noon sunny sky

		// SolarFluxGenerator pushes out bottom/sides (NEVER top solar glass!); BioDistiller accepts power via TOP port!
		BlockPos genPos = new BlockPos(2, 3, 2);
		BlockPos distPos = new BlockPos(2, 2, 2);
		helper.setBlock(distPos.below(), Blocks.STONE);
		helper.setBlock(distPos, ModBlocks.BIO_DISTILLER);
		helper.setBlock(genPos, ModBlocks.SOLAR_FLUX_GENERATOR);

		// Verify directional power ports: Solar top = null, BioDistiller side = null, BioDistiller top != null!
		helper.assertTrue(
			EnergyStorage.SIDED.find(level, helper.absolutePos(genPos), Direction.UP) == null,
			"Solar Flux Generator must NOT connect cables to top photovoltaic glass"
		);
		helper.assertTrue(
			EnergyStorage.SIDED.find(level, helper.absolutePos(distPos), Direction.NORTH) == null
				&& EnergyStorage.SIDED.find(level, helper.absolutePos(distPos), Direction.UP) != null,
			"Bio-Distiller must accept power via TOP cable socket only"
		);

		// Verify universal ItemStorage.SIDED pipe lookup on Bio-Distiller
		helper.assertTrue(
			ItemStorage.SIDED.find(level, helper.absolutePos(distPos), null) != null,
			"Expected universal ItemStorage.SIDED lookup on Bio-Distiller for pipe mods"
		);

		// Verify LeadEnergyCellItem SimpleEnergyItem charge/discharge
		ItemStack cell = new ItemStack(ModItems.LEAD_ENERGY_CELL);
		LeadEnergyCellItem cellItem = (LeadEnergyCellItem) ModItems.LEAD_ENERGY_CELL;
		cellItem.setStoredEnergy(cell, 50_000L);
		helper.assertTrue(cellItem.getStoredEnergy(cell) == 50_000L, "Expected Lead Energy Cell to store 50,000 E");

		// Verify MissionCodexGrantState grants once per player UUID
		MissionCodexGrantState grants = MissionCodexGrantState.get(level.getServer().overworld());
		java.util.UUID testUuid = java.util.UUID.randomUUID();
		helper.assertTrue(grants.tryMarkGranted(testUuid), "First join should grant Mission Codex");
		helper.assertFalse(grants.tryMarkGranted(testUuid), "Second join must not duplicate Mission Codex");

		BioDistillerBlockEntity distiller = helper.getBlockEntity(distPos);
		SolarFluxGeneratorBlockEntity gen = helper.getBlockEntity(genPos);

		helper.runAfterDelay(20, () -> {
			helper.assertTrue(gen.lastOutputPerTick() > 0L, "Expected Solar Flux Generator to produce solar energy");
			helper.assertTrue(
				distiller.energyStorage().getAmount() > 0L,
				"Expected Solar Flux Generator to push energy via universal EnergyStorage.SIDED into adjacent machine"
			);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "exoplanet_identity", skyAccess = true, timeoutTicks = 120)
	public void exoplanetCustomTerrainBlocksAndLandmarksAndNativeFuelRecipesWork(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();

		// Verify all 4 exoplanet major ruins build cleanly with custom planet blocks & relic centerpieces
		ServerLevel heph = server.getLevel(ResourceKey.create(Registries.DIMENSION, ExoplanetRoute.HEPHAESTUS_IV.dimensionId()));
		ServerLevel pelagia = server.getLevel(ResourceKey.create(Registries.DIMENSION, ExoplanetRoute.PELAGIA_9.dimensionId()));
		ServerLevel nyx = server.getLevel(ResourceKey.create(Registries.DIMENSION, ExoplanetRoute.NYX_0.dimensionId()));
		ServerLevel sanct = server.getLevel(ResourceKey.create(Registries.DIMENSION, ExoplanetRoute.SANCTUARY.dimensionId()));
		helper.assertTrue(heph != null && pelagia != null && nyx != null && sanct != null, "All 4 Erebus dimensions must exist");

		BlockPos hephBase = ExoplanetLandmarkBuilder.ensureLandmarkBuilt(heph, ExoplanetRoute.HEPHAESTUS_IV);
		helper.assertTrue(heph.getBlockState(hephBase.above()).is(ModBlocks.FUSION_RELAY_WRECKAGE), "Hephaestus Forge Tower must contain Fusion Relay");
		helper.assertTrue(heph.getBlockState(hephBase.offset(-5, 0, -5)).is(ModBlocks.CHISELED_PYROCLAST), "Hephaestus Forge Tower must use custom Pyroclast blocks");

		BlockPos pelBase = ExoplanetLandmarkBuilder.ensureLandmarkBuilt(pelagia, ExoplanetRoute.PELAGIA_9);
		helper.assertTrue(pelagia.getBlockState(pelBase.above(2)).is(ModBlocks.ABYSSAL_VENT), "Pelagia Dome must contain Abyssal Bio-Vent");
		helper.assertTrue(pelagia.getBlockState(pelBase.offset(-5, 0, 0)).is(ModBlocks.PRESSURE_HULL_PLATING), "Pelagia Dome must use Pressure Hull Plating");

		BlockPos nyxBase = ExoplanetLandmarkBuilder.ensureLandmarkBuilt(nyx, ExoplanetRoute.NYX_0);
		helper.assertTrue(nyx.getBlockState(nyxBase.above(2)).is(ModBlocks.CRYO_BEACON), "Nyx Observatory must contain Cryo Beacon");
		helper.assertTrue(nyx.getBlockState(nyxBase.offset(-5, 0, -5)).is(ModBlocks.ZERO_K_PLATING), "Nyx Observatory must use Zero-K Plating");

		BlockPos sanctBase = ExoplanetLandmarkBuilder.ensureLandmarkBuilt(sanct, ExoplanetRoute.SANCTUARY);
		helper.assertTrue(sanct.getBlockState(sanctBase.offset(-4, 0, -4)).is(ModBlocks.ARK_TITANIUM_PLATING), "Sanctuary Monument must use Ark Titanium Plating");

		// Verify all 5 Starship Fuel Cell recipes (Bio-Fuel + 4 native exoplanet fuel paths) loaded in RecipeManager
		var rm = server.getRecipeManager();
		for (String id : new String[]{
			"starship_fuel_cell_bio",
			"starship_fuel_cell_hephaestus",
			"starship_fuel_cell_pelagia",
			"starship_fuel_cell_nyx",
			"starship_fuel_cell_sanctuary"
		}) {
			helper.assertTrue(
				rm.byKey(com.galacticpurpose.GalacticPurpose.id(id)).isPresent(),
				"Missing Starship Fuel Cell recipe: " + id
			);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "starship_link_lockout", skyAccess = true, timeoutTicks = 120)
	public void starshipOriginLockoutPropulsiveScannerRunwayAndWalkableOrbitalCabinWork(GameTestHelper helper) {
		ServerLevel overworld = helper.getLevel();
		MinecraftServer server = overworld.getServer();

		// 1. Build a stable Wormhole Core & confirm WormholeLinkRegistry marks it OPEN
		BlockPos coreRel = new BlockPos(4, 5, 4);
		BlockPos coreAbs = helper.absolutePos(coreRel);
		buildWormholeFrame(helper, coreRel);
		WormholeCoreBlockEntity core = helper.getBlockEntity(coreRel);
		core.configureStablePreset(overworld, ExoplanetRoute.HEPHAESTUS_IV, WormholeTier.PERSONAL);

		WormholeLinkRegistry registry = WormholeLinkRegistry.get(server);
		helper.assertTrue(
			registry.queryLiveStatus(server, overworld.dimension().location(), coreAbs) == WormholeLinkCalculator.LinkStatus.OPEN,
			"Open Wormhole Core must report OPEN in WormholeLinkRegistry"
		);

		// 2. Verify Natural Terrain Propulsive Landing Scanner (zero artificial launchpad; hydro-pontoons on Pelagia-9!)
		ServerLevel heph = server.getLevel(ResourceKey.create(Registries.DIMENSION, ExoplanetRoute.HEPHAESTUS_IV.dimensionId()));
		ServerLevel pelagia = server.getLevel(ResourceKey.create(Registries.DIMENSION, ExoplanetRoute.PELAGIA_9.dimensionId()));
		ServerLevel transit = server.getLevel(OrbitalTransitManager.ORBITAL_TRANSIT_KEY);
		helper.assertTrue(heph != null && pelagia != null && transit != null, "Hephaestus, Pelagia, and orbital_transit must exist");

		StarshipLandingCalculator.LandingSite hephSite = StarshipLandingCalculator.findNaturalLandingSite(heph, ExoplanetRoute.HEPHAESTUS_IV);
		StarshipLandingCalculator.LandingSite pelSite = StarshipLandingCalculator.findNaturalLandingSite(pelagia, ExoplanetRoute.PELAGIA_9);
		helper.assertFalse(hephSite.hydroPontoon(), "Hephaestus-IV natural landing should not deploy ocean hydro-pontoons");
		helper.assertTrue(pelSite.hydroPontoon(), "Pelagia-9 ocean landing must deploy buoyant hydro-pontoons");
		helper.assertFalse(
			heph.getBlockState(new BlockPos(hephSite.x(), hephSite.y(), hephSite.z())).is(ModBlocks.WORMHOLE_RETURN_BEACON),
			"Exoplanet landing sites must NOT auto-spawn single-block return beacons"
		);

		// 3. Simulate multiplayer sabotage: break Origin Wormhole Core -> live link MUST flip to DESTROYED!
		overworld.removeBlock(coreAbs, false);
		WormholeLinkCalculator.LinkStatus afterSabotage = registry.queryLiveStatus(server, overworld.dimension().location(), coreAbs);
		helper.assertTrue(
			afterSabotage == WormholeLinkCalculator.LinkStatus.DESTROYED,
			"Breaking Origin Wormhole must immediately flip status to DESTROYED, got " + afterSabotage
		);
		helper.assertTrue(
			WormholeLinkCalculator.evaluateOrbitalLaunch(true, afterSabotage, 2000) == WormholeLinkCalculator.LaunchDecision.ABORTED_WORMHOLE_OFFLINE,
			"Destroyed Origin Wormhole must strictly abort exoplanet liftoff"
		);

		// 4. Verify Magnetic Launch Runway + Horizontal Horizon Lander + Walkable 11x7x21 Panoramic Cabin & Cargo Sync!
		BlockPos runwayPad = WormholeMultiblockValidator.buildColossalLaunchRunway(overworld, coreAbs.above(16), Direction.NORTH);
		helper.assertTrue(
			overworld.getBlockState(runwayPad).is(ModBlocks.SHIP_ASSEMBLY_PAD),
			"Colossal Launch Runway must place Ship Assembly Pad at launch origin"
		);
		InterstellarShipEntity testShip = InterstellarShipEntity.spawnParked(overworld, coreAbs.getX() + 0.5, coreAbs.getY() + 1.0, coreAbs.getZ() + 0.5, 90.0f, 2500, false);
		testShip.inventory().setItem(0, new ItemStack(ModItems.FUSION_CORE, 3));
		var cargoTag = testShip.exportCargoTag(server.registryAccess());
		OrbitalShipCabinBuilder.buildCabin(transit, 0, cargoTag, server.registryAccess());

		BlockPos helmPos = OrbitalShipCabinBuilder.helmPos(0);
		BlockPos lockerPos = OrbitalShipCabinBuilder.cargoLockerPos(0);
		BlockPos frontGlass = OrbitalShipCabinBuilder.cabinOrigin(0).offset(0, 3, 10);
		BlockPos rearGlass = OrbitalShipCabinBuilder.cabinOrigin(0).offset(0, 3, -10);
		helper.assertTrue(transit.getBlockState(helmPos).is(ModBlocks.STARSHIP_HELM), "Orbital cabin must place Bridge Helm");
		helper.assertTrue(transit.getBlockState(frontGlass).is(ModBlocks.REINFORCED_VIEWPORT_GLASS), "Orbital cabin front nose must have panoramic Reinforced Viewport Glass");
		helper.assertTrue(transit.getBlockState(rearGlass).is(ModBlocks.REINFORCED_VIEWPORT_GLASS), "Orbital cabin stern must have unobstructed Reinforced Viewport Glass");
		var seats = transit.getEntitiesOfClass(com.galacticpurpose.entity.StarshipSeatEntity.class, new AABB(helmPos).inflate(4.0));
		helper.assertTrue(!seats.isEmpty(), "Orbital cabin must spawn a sittable Captain Command Chair behind the Bridge Helm");
		var lockerBe = transit.getBlockEntity(lockerPos);
		helper.assertTrue(
			lockerBe instanceof com.galacticpurpose.block.StarshipCargoLockerBlockEntity locker
				&& locker.getItem(0).is(ModItems.FUSION_CORE) && locker.getItem(0).getCount() == 3,
			"Orbital cabin Cargo Locker must preserve live synced ship cargo items"
		);
		testShip.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "starship_zero_g_pack_lock", timeoutTicks = 120)
	public void starshipZeroGPackUpAndArrivalLockWork(GameTestHelper helper) {
		ServerLevel overworld = helper.getLevel();
		MinecraftServer server = overworld.getServer();
		BlockPos spawn = helper.absolutePos(new BlockPos(4, 2, 4));
		helper.setBlock(new BlockPos(4, 1, 4), Blocks.STONE);

		// 1. Verify Zero-G ship physics & Survival Pack-Up roundtrip (Fuel + Flux preserved, Cargo dropped safely)
		InterstellarShipEntity ship = InterstellarShipEntity.spawnParked(
			overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 90.0f, 1850, 420_000L, false
		);
		helper.assertTrue(ship.isNoGravity(), "Horizon Lander must always run zero-gravity (isNoGravity == true)");
		ship.inventory().setItem(0, new ItemStack(ModItems.FUSION_CORE, 2));

		boolean packed = ship.packUpIntoItem(null);
		helper.assertTrue(packed, "Parked ship must pack cleanly into a Blueprint item");
		helper.assertTrue(ship.isRemoved(), "Packed ship entity must be discarded");

		AABB dropBox = new AABB(spawn).inflate(4.0);
		var droppedItems = overworld.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, dropBox);
		ItemStack blueprintStack = ItemStack.EMPTY;
		boolean droppedCargo = false;
		for (var itemEnt : droppedItems) {
			ItemStack st = itemEnt.getItem();
			if (st.is(ModItems.STARSHIP_BLUEPRINT)) {
				blueprintStack = st;
			} else if (st.is(ModItems.FUSION_CORE) && st.getCount() == 2) {
				droppedCargo = true;
			}
			itemEnt.discard();
		}
		helper.assertTrue(!blueprintStack.isEmpty() && com.galacticpurpose.item.StarshipBlueprintItem.isPacked(blueprintStack),
			"Packing ship must drop a packed Starship Blueprint item");
		helper.assertTrue(droppedCargo, "Packing ship must safely drop onboard cargo items");
		helper.assertTrue(com.galacticpurpose.item.StarshipBlueprintItem.readPackedFuel(blueprintStack, 0) == 1850,
			"Packed blueprint must preserve exact remaining fuel");
		helper.assertTrue(com.galacticpurpose.item.StarshipBlueprintItem.readPackedEnergy(blueprintStack, 0L) == 420_000L,
			"Packed blueprint must preserve exact remaining flux energy");

		InterstellarShipEntity restored = InterstellarShipEntity.spawnParked(
			overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0.0f,
			com.galacticpurpose.item.StarshipBlueprintItem.readPackedFuel(blueprintStack, 0),
			com.galacticpurpose.item.StarshipBlueprintItem.readPackedEnergy(blueprintStack, 0L),
			false
		);
		helper.assertTrue(restored.fuelUnits() == 1850, "Restored ship must carry packed fuel");
		helper.assertTrue(restored.energyStored() == 420_000L, "Restored ship must carry packed flux energy");
		restored.discard();

		// 2. Verify glide approach spawn pre-loads landing chunks cleanly & starts in glide pitch -18 deg
		InterstellarShipEntity glideShip = InterstellarShipEntity.spawnForAutoDescent(
			overworld, spawn.getX() + 0.5, spawn.getY() + 60.0, spawn.getZ() + 0.5,
			spawn.getY(), false, 1500, 200_000L,
			new net.minecraft.nbt.CompoundTag(), server.registryAccess(),
			overworld.dimension().location(), spawn
		);
		helper.assertTrue(glideShip.pitchDeg() < 0.0f, "Glide approach must spawn nose-down (-18 deg), got " + glideShip.pitchDeg());
		helper.assertTrue(Math.abs(glideShip.getZ() - (spawn.getZ() + 148.5)) < 1.0,
			"Glide approach must spawn ~148 blocks upwind of target LZ at +118m sky altitude");
		helper.assertTrue(Math.abs(glideShip.getY() - (spawn.getY() + 118.0)) < 1.0,
			"Glide approach must spawn at landingY + 118m for dramatic atmospheric descent");
		glideShip.discard();

		// 3. Verify 30s deep-space transit Arrival Lock (cannot engage re-entry while elapsedTicks < CRUISE_DURATION_TICKS)
		var state = com.galacticpurpose.ship.OrbitalTransitState.get(server);
		java.util.UUID fakeId = java.util.UUID.randomUUID();
		var session = state.createSession(
			fakeId, false, ExoplanetRoute.HEPHAESTUS_IV,
			overworld.dimension().location(), spawn, 2000, 250_000L, new net.minecraft.nbt.CompoundTag()
		);
		session.elapsedTicks = 200; // only 10s into 30s transit!
		helper.assertFalse(
			OrbitalTransitManager.canEngageSession(session),
			"Mid-cruise session (< 600 ticks) must reject early auto-descent activation"
		);
		session.elapsedTicks = com.galacticpurpose.ship.StarshipFlightPhysics.CRUISE_DURATION_TICKS;
		helper.assertTrue(
			OrbitalTransitManager.canEngageSession(session),
			"Session at arrival (>= 600 ticks) must unlock auto-descent engagement"
		);
		state.removeSession(fakeId);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "starship_flight_director", timeoutTicks = 380)
	public void flightDirectorBindsConsumesDistanceFuelAndFerryLandsShip(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos start = helper.absolutePos(new BlockPos(2, 2, 2));
		BlockPos dest = helper.absolutePos(new BlockPos(28, 2, 2));
		for (int x = 1; x <= 30; x++) {
			helper.setBlock(new BlockPos(x, 1, 2), Blocks.STONE);
		}

		// Face AWAY (yaw = +90 -> -X, while dest is +X) to test zero-snap curved banking turn!
		InterstellarShipEntity ship = InterstellarShipEntity.spawnParked(
			level, start.getX() + 0.5, start.getY(), start.getZ() + 0.5, 90.0f, 300, 100_000L, false
		);

		ItemStack director = new ItemStack(ModItems.FLIGHT_DIRECTOR);
		com.galacticpurpose.item.StarshipFlightDirectorItem.bindShip(director, ship, null);
		helper.assertTrue(
			ship.getUUID().equals(com.galacticpurpose.item.StarshipFlightDirectorItem.getBoundShipUuid(director)),
			"Flight Director must store bound ship UUID in CustomData"
		);

		// Too close (< 6 blocks) must reject without burning fuel
		helper.assertFalse(
			ship.tryStartRelocationFlight(null, start.getX() + 2.5, start.getY(), start.getZ() + 0.5),
			"Relocation < 6 blocks must be rejected"
		);
		helper.assertTrue(ship.fuelUnits() == 300, "Rejected relocation must not burn fuel");

		// Too far or insufficient fuel (> 240 blocks -> > 300 fuel) must reject without burning fuel
		helper.assertFalse(
			ship.tryStartRelocationFlight(null, start.getX() + 300.5, start.getY(), start.getZ() + 0.5),
			"Relocation exceeding remaining fuel must be rejected"
		);
		helper.assertTrue(ship.fuelUnits() == 300, "Insufficient-fuel relocation must not burn fuel");

		// Valid 26-block ferry flight: preserves initial heading (zero instant yaw snap) & starts live gradual fuel burn!
		int expectedCost = com.galacticpurpose.wormhole.WormholeLinkCalculator.computeRelocationFuelCost(26.0);
		boolean started = ship.tryStartRelocationFlight(null, dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5);
		helper.assertTrue(started, "Valid relocation must launch ship autonomously");
		helper.assertTrue(
			ship.shipMode() == InterstellarShipEntity.MODE_RELOCATING && Math.abs(ship.getYRot() - 90.0f) < 0.1f,
			"Expected MODE_RELOCATING and zero instant yaw snap at ignition"
		);
		helper.assertTrue(
			ship.fuelUnits() == 300,
			"Fuel should burn smoothly along the flight instead of disappearing in tick 0"
		);

		// Verify spool (0) -> banking climb turn (subPhase 1, rollDeg != 0) -> MODE_AUTO_DESCENT -> MODE_PARKED with exact total fuel consumed!
		helper.runAfterDelay(82, () -> {
			helper.assertTrue(
				ship.relocateSubPhase() == 1 || ship.shipMode() == InterstellarShipEntity.MODE_AUTO_DESCENT,
				"Expected ship to clear 3s spool and climb airborne"
			);
			helper.assertTrue(
				ship.fuelUnits() < 300 && Math.abs(ship.rollDeg()) > 4.0f,
				"Expected progressive fuel burn & visible airplane wing bank angle during curved turn, fuel="
					+ ship.fuelUnits() + " roll=" + ship.rollDeg()
			);
			helper.succeedWhen(() -> {
				double finalDist = Math.hypot(ship.getX() - (dest.getX() + 0.5), ship.getZ() - (dest.getZ() + 0.5));
				helper.assertTrue(
					finalDist <= 2.5 && ship.shipMode() == InterstellarShipEntity.MODE_PARKED && ship.fuelUnits() == 300 - expectedCost,
					"Expected curved-turn ferry ship to reach LZ parked with exact final fuel, dist=" + finalDist
						+ " mode=" + ship.shipMode() + " fuel=" + ship.fuelUnits()
						+ " sub=" + ship.relocateSubPhase() + " ticks=" + ship.relocateTicks()
						+ " pos=" + ship.blockPosition() + " yaw=" + ship.getYRot()
				);
				ship.discard();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "starship_gravity_blast", timeoutTicks = 100)
	public void parkedShipFallsUnderGravityOverCraterAndReactsToBlastImpulse(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos lowerFloor = helper.absolutePos(new BlockPos(4, 1, 4));
		helper.setBlock(new BlockPos(4, 1, 4), Blocks.STONE);
		helper.setBlock(new BlockPos(4, 5, 4), Blocks.STONE);

		BlockPos topPad = helper.absolutePos(new BlockPos(4, 6, 4));
		InterstellarShipEntity ship = InterstellarShipEntity.spawnParked(
			level, topPad.getX() + 0.5, topPad.getY(), topPad.getZ() + 0.5, 0.0f, 1000, 100_000L, false
		);
		ship.applyBlastImpulse(new net.minecraft.world.phys.Vec3(0.0, 0.28, 0.0), 14.0f, -18.0f);
		helper.setBlock(new BlockPos(4, 5, 4), Blocks.AIR);

		helper.runAfterDelay(15, () -> {
			helper.assertTrue(
				Math.abs(ship.rollDeg()) > 0.5f && ship.getY() != topPad.getY(),
				"Blast impulse & crater void must move/rock parked lander under planetary gravity"
			);
			helper.runAfterDelay(45, () -> {
				helper.assertTrue(
					Math.abs(ship.getY() - (lowerFloor.getY() + 1.0)) <= 0.35,
					"Parked ship must settle cleanly onto lower crater floor y=" + (lowerFloor.getY() + 1.0) + ", was " + ship.getY()
				);
				ship.discard();
				helper.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "wormhole_ship_gate", skyAccess = true, timeoutTicks = 80)
	public void unshieldedPlayerWalkingIntoWormholeIsRepelledAndNotTeleported(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos corePos = new BlockPos(4, 5, 4);
		helper.setBlock(corePos, ModBlocks.WORMHOLE_CORE);
		buildWormholeFrame(helper, corePos);
		WormholeCoreBlockEntity core = helper.getBlockEntity(corePos);
		core.configureStablePreset(level, ExoplanetRoute.HEPHAESTUS_IV, WormholeTier.PERSONAL);

		Player bare = helper.makeMockPlayer(GameType.SURVIVAL);
		BlockPos portalAbs = helper.absolutePos(corePos.below());
		bare.setPos(portalAbs.getX() + 0.5, portalAbs.getY() + 0.1, portalAbs.getZ() + 0.5);

		// Simulate stepping directly inside open WORMHOLE_PORTAL without a Horizon Lander
		WormholeCoreBlockEntity.repelUnshieldedPlayer(level, portalAbs, helper.absolutePos(corePos), bare);
		helper.assertTrue(
			bare.level().dimension().equals(Level.OVERWORLD) && bare.isOnPortalCooldown(),
			"Unshielded player must remain in Overworld and receive portal repulsion cooldown"
		);
		helper.assertTrue(
			bare.getHealth() < bare.getMaxHealth(),
			"Unshielded Survival traveler hitting raw wormhole tidal shear must take hazard damage"
		);
		// Clicking GUI 'Enter' button (id=2) on open core must NOT warp bare player either
		core.handleMenuButton(bare, 2);
		helper.assertTrue(bare.level().dimension().equals(Level.OVERWORLD), "GUI Enter button must require Horizon Lander transit");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "bunker_leakage", skyAccess = true, timeoutTicks = 80)
	public void leakyBunkerAndLeadedDoorControlRadiationShielding(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		for (int dx = 2; dx <= 6; dx++) {
			for (int dz = 2; dz <= 6; dz++) {
				helper.setBlock(dx, 1, dz, ModBlocks.LEAD_CONCRETE);
				helper.setBlock(dx, 4, dz, ModBlocks.LEADED_GLASS);
				boolean edge = dx == 2 || dx == 6 || dz == 2 || dz == 6;
				if (edge) {
					boolean corner = (dx == 2 || dx == 6) && (dz == 2 || dz == 6);
					Block wall = corner ? ModBlocks.LEAD_CONCRETE : ModBlocks.LEADED_GLASS;
					helper.setBlock(dx, 2, dz, wall);
					helper.setBlock(dx, 3, dz, wall);
				}
			}
		}
		// Install closed Lead Reinforced Door on north wall (dx=4, dz=2)
		helper.setBlock(new BlockPos(4, 2, 2), ModBlocks.LEADED_DOOR.defaultBlockState()
			.setValue(DoorBlock.FACING, Direction.SOUTH)
			.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER)
			.setValue(DoorBlock.OPEN, false));
		helper.setBlock(new BlockPos(4, 3, 2), ModBlocks.LEADED_DOOR.defaultBlockState()
			.setValue(DoorBlock.FACING, Direction.SOUTH)
			.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)
			.setValue(DoorBlock.OPEN, false));

		BlockPos eyeAbs = helper.absolutePos(new BlockPos(4, 3, 4));
		RadiationShelterChecker.ShelterAssessment sealed = RadiationShelterChecker.evaluateShelter(level, eyeAbs);
		helper.assertTrue(sealed.isFullySealed(), "Sealed bunker with closed Leaded Door must have 0% leak, got " + sealed.leakagePercent());

		// Open door -> must immediately register leak!
		helper.setBlock(new BlockPos(4, 2, 2), ModBlocks.LEADED_DOOR.defaultBlockState()
			.setValue(DoorBlock.FACING, Direction.SOUTH)
			.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER)
			.setValue(DoorBlock.OPEN, true));
		helper.setBlock(new BlockPos(4, 3, 2), ModBlocks.LEADED_DOOR.defaultBlockState()
			.setValue(DoorBlock.FACING, Direction.SOUTH)
			.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)
			.setValue(DoorBlock.OPEN, true));
		RadiationShelterChecker.ShelterAssessment doorOpen = RadiationShelterChecker.evaluateShelter(level, eyeAbs);
		helper.assertTrue(!doorOpen.isFullySealed() && doorOpen.leakagePercent() > 0.0, "Opening Leaded Door must leak radiation");

		// Re-close door, then punch 1 glass hole vs wider breach
		helper.setBlock(new BlockPos(4, 2, 2), ModBlocks.LEADED_DOOR.defaultBlockState()
			.setValue(DoorBlock.FACING, Direction.SOUTH)
			.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER)
			.setValue(DoorBlock.OPEN, false));
		helper.setBlock(new BlockPos(4, 3, 2), ModBlocks.LEADED_DOOR.defaultBlockState()
			.setValue(DoorBlock.FACING, Direction.SOUTH)
			.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)
			.setValue(DoorBlock.OPEN, false));
		helper.setBlock(new BlockPos(2, 3, 4), Blocks.AIR);
		RadiationShelterChecker.ShelterAssessment oneHole = RadiationShelterChecker.evaluateShelter(level, eyeAbs);
		helper.assertTrue(!oneHole.isFullySealed() && oneHole.leakagePercent() > 0.0,
			"Punching 1 wall block must report non-zero leak, got " + oneHole.leakagePercent());

		helper.setBlock(new BlockPos(2, 3, 3), Blocks.AIR);
		helper.setBlock(new BlockPos(2, 3, 5), Blocks.AIR);
		helper.setBlock(new BlockPos(2, 2, 3), Blocks.AIR);
		helper.setBlock(new BlockPos(2, 2, 4), Blocks.AIR);
		helper.setBlock(new BlockPos(2, 2, 5), Blocks.AIR);
		RadiationShelterChecker.ShelterAssessment bigBreach = RadiationShelterChecker.evaluateShelter(level, eyeAbs);
		helper.assertTrue(bigBreach.leakagePercent() > oneHole.leakagePercent(),
			"Wider wall breach must produce greater leak (" + bigBreach.leakagePercent() + " <= " + oneHole.leakagePercent() + ")");

		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "structure_assembler", timeoutTicks = 80)
	public void structureAssemblerBuildsPersonalAndFlagsObstacles(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos coreRel = new BlockPos(4, 5, 4);
		BlockPos coreAbs = helper.absolutePos(coreRel);
		helper.setBlock(coreRel, ModBlocks.WORMHOLE_CORE);
		// Place an obstructing stone block inside required clear portal slot (0, -2, 0)
		helper.setBlock(coreRel.offset(0, -2, 0), Blocks.STONE);

		Player builder = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack wrench = new ItemStack(ModItems.STRUCTURE_ASSEMBLER);
		builder.getInventory().add(new ItemStack(ModBlocks.WORMHOLE_INJECTOR, 1));
		builder.getInventory().add(new ItemStack(ModBlocks.LEAD_CONCRETE, 16));
		builder.getInventory().add(new ItemStack(ModBlocks.WORMHOLE_STABILIZER_PYLON, 4));

		WormholeAssemblerCalculator.ScanResult scanWithRock = WormholeAssemblerCalculator.scan(level, coreAbs, WormholeTier.PERSONAL);
		helper.assertTrue(scanWithRock.obstructions().size() == 1, "Expected 1 clear-zone stone obstruction");

		// Click repeatedly with Structure Assembler until all 21 blocks are placed from inventory
		for (int i = 0; i < 25; i++) {
			StructureAssemblerItem.assembleOnCore(level, coreAbs, builder, wrench);
		}
		helper.assertTrue(StructureAssemblerItem.countBlockItem(builder, ModBlocks.LEAD_CONCRETE) == 0, "Expected 16 Lead Concrete consumed");
		helper.assertTrue(StructureAssemblerItem.countBlockItem(builder, ModBlocks.WORMHOLE_STABILIZER_PYLON) == 0, "Expected 4 Pylons consumed");
		helper.assertFalse(WormholeMultiblockValidator.validate(level, coreAbs).valid(), "Stone obstacle should still fail validation until mined");

		// Clear the obstructing stone and verify validation passes 100%
		helper.setBlock(coreRel.offset(0, -2, 0), Blocks.AIR);
		helper.assertTrue(WormholeMultiblockValidator.validate(level, coreAbs).valid(), "Structure should validate once obstacle is cleared");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "mars_stability", timeoutTicks = 120)
	public void marsBreathableStays100PercentDuringRedGiantCountdown(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ModConfig.get().setMarsTerraformingTestMode(true);
		MarsTerraformingState state = MarsTerraformingState.get(level);
		state.setPercents(100.0f, 100.0f, 100.0f);
		state.activateRedGiant(level, true);
		state.setStormPhaseForTesting(level, SolarStormPhase.COUNTDOWN);

		helper.runAfterDelay(50, () -> {
			MarsProgressSnapshot snap = state.snapshot();
			boolean ok = snap.breathable() && snap.oxygenPercent() >= 100.0f && Math.round(snap.terraformingIndex()) == 70000L;
			ModConfig.get().setMarsTerraformingTestMode(false);
			state.activateRedGiant(level, false);
			helper.assertTrue(ok, "Calm Red Giant countdown must not strip 100% Ti=70000 down to Flora flicker, got Ti="
				+ Math.round(snap.terraformingIndex()) + " O2=" + snap.oxygenPercent());
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "powered_suits", timeoutTicks = 60)
	public void poweredSuitsDrainChestplateAndInventoryCellsAndChargeViaPad(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Player mockPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
		ItemStack chest = new ItemStack(ModItems.THERMAL_CHESTPLATE);
		mockPlayer.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.THERMAL_HELMET));
		mockPlayer.setItemSlot(EquipmentSlot.CHEST, chest);
		mockPlayer.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.THERMAL_LEGGINGS));
		mockPlayer.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.THERMAL_BOOTS));

		// Empty suit fails active RF shield consumption
		helper.assertFalse(
			SuitEnergyHelper.tryConsumeShieldEnergy(mockPlayer, SuitEnergyHelper.HazardMode.OVERWORLD_TERMINAL, 20),
			"Uncharged chestplate must not provide active RF shield"
		);

		// Charge chestplate and verify 1,000 RF (50 RF/t * 20) deduction
		SimpleEnergyItem.setStoredEnergyUnchecked(chest, 10_000L);
		helper.assertTrue(
			SuitEnergyHelper.tryConsumeShieldEnergy(mockPlayer, SuitEnergyHelper.HazardMode.OVERWORLD_TERMINAL, 20),
			"Charged chestplate should sustain active shield"
		);
		helper.assertTrue(
			SuitEnergyHelper.getChestplateEnergy(mockPlayer) == 9_000L,
			"Expected 9,000 RF remaining on chestplate after 20t TERMINAL check"
		);

		// Drop chestplate below threshold and add charged LeadEnergyCell to inventory
		SimpleEnergyItem.setStoredEnergyUnchecked(chest, 200L);
		ItemStack cell = new ItemStack(ModItems.LEAD_ENERGY_CELL);
		((LeadEnergyCellItem) ModItems.LEAD_ENERGY_CELL).setStoredEnergy(cell, 25_000L);
		mockPlayer.getInventory().add(cell);
		helper.assertTrue(
			SuitEnergyHelper.tryConsumeShieldEnergy(mockPlayer, SuitEnergyHelper.HazardMode.OVERWORLD_TERMINAL, 20),
			"Suit should automatically pull backup power from inventory Lead Energy Cell"
		);
		helper.assertTrue(
			((LeadEnergyCellItem) ModItems.LEAD_ENERGY_CELL).getStoredEnergy(cell) < 25_000L,
			"Inventory Lead Energy Cell must discharge when topping up suit"
		);

		// Verify SuitChargerBlockEntity EnergyStorage.SIDED insertion
		BlockPos chargerRel = new BlockPos(2, 2, 2);
		helper.setBlock(chargerRel, ModBlocks.SUIT_CHARGER);
		EnergyStorage chargerSided = EnergyStorage.SIDED.find(level, helper.absolutePos(chargerRel), Direction.NORTH);
		helper.assertTrue(chargerSided != null && chargerSided.supportsInsertion(),
			"SuitCharger must expose EnergyStorage.SIDED insertion");
		try (Transaction tx = Transaction.openOuter()) {
			long inserted = chargerSided.insert(8_000L, tx);
			tx.commit();
			helper.assertTrue(inserted == 8_000L, "Expected 8,000 RF accepted into SuitCharger");
		}
		helper.assertTrue(
			level.getBlockEntity(helper.absolutePos(chargerRel)) instanceof SuitChargerBlockEntity chargerBe
				&& chargerBe.energyStorage().getAmount() == 8_000L,
			"SuitChargerBlockEntity buffer must hold 8,000 RF"
		);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "nutri_synthesizer", timeoutTicks = 120)
	public void nutriSynthesizerCraftsMarsStewOrderIndependently(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = new BlockPos(2, 2, 2);
		helper.setBlock(pos, ModBlocks.NUTRI_SYNTHESIZER);

		NutriSynthesizerBlockEntity synth =
			(NutriSynthesizerBlockEntity) level.getBlockEntity(helper.absolutePos(pos));
		helper.assertTrue(synth != null, "NutriSynthesizerBlockEntity must exist");
		synth.setItem(0, new ItemStack(ModItems.CREATIVE_ENERGY_CELL));
		// Reverse ingredient order intentionally to verify order-independent matching
		synth.setItem(1, new ItemStack(Items.POTATO, 2));
		synth.setItem(2, new ItemStack(ModItems.MARS_BIO_ESSENCE, 2));

		helper.assertTrue(
			ExoNutritionRules.NutriRecipe.findMatch(
				new ItemStack(ModItems.GOLDEN_SANCTUARY_NECTAR),
				new ItemStack(ModItems.ROASTED_EMBER_CAP)
			) == ExoNutritionRules.NutriRecipe.ARK_FEAST,
			"Gourmet Ark Feast synthesis recipe must resolve cleanly"
		);

		helper.runAfterDelay(NutriSynthesizerBlockEntity.PROCESS_TICKS + 6, () -> {
			ItemStack output = synth.getItem(3);
			helper.assertTrue(output.is(ModItems.HYDROPONIC_MARS_STEW) && output.getCount() >= 2,
				"Expected at least 2x Hydroponic Mars Stew crafted, got " + output);
			helper.assertBlockProperty(pos, NutriSynthesizerBlock.LIT, true);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "exo_nutrition", skyAccess = true, timeoutTicks = 80)
	public void exoNutritionBlocksOpenSkyTerminalCropsWhileAllowingGreenhouse(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		long originalDayTime = level.getDayTime();
		// Day 35+ (CRITICAL) already blocks exposed crops & saplings unless sheltered under glass or solid roof
		level.setDayTime(36L * 24000L + 6000L);
		try {
			BlockPos exposedFarmland = new BlockPos(1, 2, 1);
			BlockPos exposedCrop = exposedFarmland.above();
			helper.setBlock(exposedFarmland, Blocks.FARMLAND);
			helper.setBlock(exposedCrop, Blocks.WHEAT);

			BlockPos shelteredFarmland = new BlockPos(5, 2, 5);
			BlockPos shelteredCrop = shelteredFarmland.above();
			helper.setBlock(shelteredFarmland, Blocks.FARMLAND);
			helper.setBlock(shelteredCrop, Blocks.WHEAT);
			// Pure transparent glass roof (without stone on top) must qualify as a greenhouse
			helper.setBlock(shelteredCrop.above(2), Blocks.GLASS);

			BlockPos exposedAbs = helper.absolutePos(exposedCrop);
			BlockPos shelteredAbs = helper.absolutePos(shelteredCrop);

			helper.assertTrue(
				ExoNutritionTicker.shouldBlockCropGrowth(level, exposedAbs),
				"Exposed crop in CRITICAL day must be blocked"
			);
			helper.assertFalse(
				ExoNutritionTicker.shouldBlockCropGrowth(level, shelteredAbs),
				"Enclosed greenhouse crop under glass roof must be allowed"
			);

			CropBlock wheat = (CropBlock) Blocks.WHEAT;
			helper.assertFalse(
				wheat.isValidBonemealTarget(level, exposedAbs, level.getBlockState(exposedAbs)),
				"Open-sky crop must reject bonemeal during TERMINAL"
			);
			helper.assertTrue(
				wheat.isValidBonemealTarget(level, shelteredAbs, level.getBlockState(shelteredAbs)),
				"Greenhouse crop must accept bonemeal even during TERMINAL"
			);
			helper.succeed();
		} finally {
			level.setDayTime(originalDayTime);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "aether_reactor", timeoutTicks = 80)
	public void aetherReactorMultiblockGeneratesHighOutputAndPushesViaPorts(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos coreRel = new BlockPos(4, 4, 4);
		BlockPos coreAbs = helper.absolutePos(coreRel);
		AetherReactorValidator.buildStructure(level, coreAbs);
		helper.assertTrue(
			AetherReactorValidator.validate(level, coreAbs).valid(),
			"Built 7x7x7 Ultimate Aether Reactor must validate"
		);

		// Breaking an inner coil pylon must fail validation cleanly
		helper.setBlock(coreRel.offset(2, 2, 0), Blocks.AIR);
		AetherReactorValidator.ValidationResult broken = AetherReactorValidator.validate(level, coreAbs);
		helper.assertFalse(broken.valid(), "Missing reactor coil must invalidate structure");
		helper.setBlock(coreRel.offset(2, 2, 0), ModBlocks.AETHER_REACTOR_COIL);
		helper.assertTrue(AetherReactorValidator.validate(level, coreAbs).valid(), "Repaired reactor must re-validate");

		// Place SuitCharger next to east AETHER_REACTOR_PORT (coreRel.offset(3, 0, 0) -> neighbor at (4, 0, 0))
		BlockPos consumerRel = coreRel.offset(4, 0, 0);
		helper.setBlock(consumerRel, ModBlocks.SUIT_CHARGER);

		AetherReactorCoreBlockEntity core = (AetherReactorCoreBlockEntity) level.getBlockEntity(coreAbs);
		helper.assertTrue(core != null, "AetherReactorCoreBlockEntity must exist");
		core.setItem(0, new ItemStack(ModItems.AETHERIUM_CRYSTAL, 2));
		core.setItem(1, new ItemStack(Items.BLUE_ICE, 2));
		ItemStack arkCell = new ItemStack(ModItems.ARK_ENERGY_CELL);
		core.setItem(2, arkCell);

		helper.runAfterDelay(30, () -> {
			SuitChargerBlockEntity consumer = (SuitChargerBlockEntity) level.getBlockEntity(helper.absolutePos(consumerRel));
			helper.assertTrue(core.isMultiblockValid(), "Reactor must remain valid after periodic check");
			helper.assertTrue(core.lastOutputPerTick() >= AetherReactorValidator.BOOSTED_OUTPUT_RF_PER_TICK,
				"Blue-Ice cooled Aether Reactor must output >= 35,000 RF/t, got " + core.lastOutputPerTick());
			helper.assertBlockProperty(coreRel, AetherReactorCoreBlock.LIT, true);
			helper.assertTrue(consumer != null && consumer.energyStorage().getAmount() > 25_000L,
				"Port must auto-push reactor RF into adjacent consumer, got "
					+ (consumer != null ? consumer.energyStorage().getAmount() : -1));
			helper.assertTrue(((ArkEnergyCellItem) ModItems.ARK_ENERGY_CELL).getStoredEnergy(core.getItem(2)) > 0L,
				"Ark Energy Cell inside Reactor charge slot must charge");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "planet_worldgen", timeoutTicks = 240)
	public void overhauledPlanetsGenerateChunksCavesAndExclusiveSanctuaryEcology(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		for (ExoplanetRoute route : ExoplanetRoute.values()) {
			ServerLevel dim = server.getLevel(ResourceKey.create(Registries.DIMENSION, route.dimensionId()));
			helper.assertTrue(dim != null, "Missing dimension for " + route.id());
			// Force-generate 3x3 chunks per planet to trigger real FeatureSorter decoration across biomes
			for (int cx = -1; cx <= 1; cx++) {
				for (int cz = -1; cz <= 1; cz++) {
					var chunk = dim.getChunk(cx, cz);
					helper.assertTrue(chunk != null, "Chunk (" + cx + "," + cz + ") failed to generate on " + route.id());
				}
			}

			if (route == ExoplanetRoute.SANCTUARY) {
				var biomeHolder = dim.getBiome(new BlockPos(8, 70, 8));
				String biomeKey = biomeHolder.unwrapKey().map(k -> k.location().toString()).orElse("");
				helper.assertTrue(
					biomeKey.startsWith(GalacticPurpose.MOD_ID + ":sanctuary_"),
					"Sanctuary surface biome must be custom galacticpurpose:sanctuary_*, got " + biomeKey
				);
			}
		}

		// Verify AetherwoodSapling accepts SANCTUARY_LOAM
		BlockPos loamRel = new BlockPos(2, 2, 2);
		helper.setBlock(loamRel, ModBlocks.SANCTUARY_LOAM);
		helper.setBlock(loamRel.above(), ModBlocks.AETHERWOOD_SAPLING);
		helper.assertTrue(
			helper.getBlockState(loamRel.above()).canSurvive(helper.getLevel(), helper.absolutePos(loamRel.above())),
			"Aetherwood sapling must root naturally on Sanctuary Loam"
		);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "exo_mobs_bosses", timeoutTicks = 80)
	public void exoMobsInstantiateCleanlyAndBossAltarSummonsTieredGuardians(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		net.minecraft.world.entity.EntityType<?>[] allCustomTypes = {
			ModEntities.SOLAR_SCORCHER, ModEntities.DUST_BURROWER,
			ModEntities.BASALT_STALKER, ModEntities.PYROCLAST_GOLEM,
			ModEntities.ABYSSAL_LURKER, ModEntities.LUMINOUS_SEA_DRIFTER,
			ModEntities.CRYO_PHASE_WISP, ModEntities.VOID_CRAWLER,
			ModEntities.LUMINOUS_GRAZER, ModEntities.AETHER_MANTA,
			ModEntities.MARTIAN_DUST_LEVIATHAN,
			ModEntities.IGNIS_FOUNDRY_WARDEN, ModEntities.CHARYBDIS_LEVIATHAN,
			ModEntities.ORPHEUS_SINGULARITY_SENTINEL, ModEntities.EREBUS_ARK_COLOSSUS
		};
		for (var type : allCustomTypes) {
			var entity = type.create(level);
			helper.assertTrue(entity != null, "Custom entity type failed to instantiate: " + type.getDescriptionId());
			entity.discard();
		}

		ServerLevel sanct = level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, ExoplanetRoute.SANCTUARY.dimensionId()));
		helper.assertTrue(sanct != null, "Sanctuary dimension must exist");
		BlockPos sanctBase = ExoplanetLandmarkBuilder.ensureLandmarkBuilt(sanct, ExoplanetRoute.SANCTUARY);
		BlockPos altarPos = sanctBase.offset(0, 1, -2);
		int altarCx = altarPos.getX() >> 4;
		int altarCz = altarPos.getZ() >> 4;
		// Force a full 4x4 chunk neighborhood around altarPos so Minecraft promotes the center chunks
		// (including X=-1..0, Z=-7..-6) to ENTITY_TICKING even on a brand-new empty CI world!
		for (int dx = -2; dx <= 1; dx++) {
			for (int dz = -2; dz <= 1; dz++) {
				sanct.setChunkForced(altarCx + dx, altarCz + dz, true);
				sanct.getChunk(altarCx + dx, altarCz + dz);
			}
		}
		helper.assertTrue(sanct.getBlockState(altarPos).is(ModBlocks.BOSS_ALTAR),
			"Sanctuary Landmark must include Guardian Awakening Altar");

		// Wait 10 ticks so Sanctuary's PersistentEntitySectionManager promotes the forced chunks to entity-accessible!
		helper.runAfterDelay(10, () -> {
			// Ensure idempotency if a previous interrupted test run persisted an altar boss in build/run/gameTest/world
			sanct.getEntitiesOfClass(TieredBossEntity.class, new AABB(altarPos).inflate(48.0)).forEach(TieredBossEntity::discard);

			Player challenger = helper.makeMockPlayer(GameType.SURVIVAL);
			var altarHit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(altarPos), Direction.UP, altarPos, false);
			// Empty-handed Survival interaction must NOT allow free infinite boss farming!
			sanct.getBlockState(altarPos).useWithoutItem(sanct, challenger, altarHit);
			helper.assertTrue(
				sanct.getEntitiesOfClass(TieredBossEntity.class, new AABB(altarPos).inflate(16.0)).isEmpty(),
				"Empty-handed Survival click must require planetary Awakening Catalyst"
			);

			// Presenting Aetherium Crystal awakens Erebus Ark Colossus (>= 800 HP) and consumes 1 crystal
			ItemStack catalyst = new ItemStack(ModItems.AETHERIUM_CRYSTAL, 2);
			sanct.getBlockState(altarPos).useItemOn(
				catalyst, sanct, challenger, net.minecraft.world.InteractionHand.MAIN_HAND, altarHit
			);
			helper.assertTrue(catalyst.getCount() == 1, "Awakening Altar must consume 1 catalyst crystal");
			var colossusList = sanct.getEntitiesOfClass(
				TieredBossEntity.class,
				new AABB(altarPos).inflate(24.0),
				b -> b.bossTier() == BossProgressionRules.BossTier.EREBUS_ARK_COLOSSUS
			);
			helper.assertTrue(!colossusList.isEmpty(), "Boss Altar on Sanctuary must summon Erebus Ark Colossus (altar=" + altarPos + ")");
			helper.assertTrue(colossusList.get(0).getMaxHealth() >= 800.0f,
				"Erebus Ark Colossus must have >= 800 HP, got " + colossusList.get(0).getMaxHealth());
			colossusList.forEach(TieredBossEntity::discard);
			for (int dx = -2; dx <= 1; dx++) {
				for (int dz = -2; dz <= 1; dz++) {
					sanct.setChunkForced(altarCx + dx, altarCz + dz, false);
				}
			}
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "stellar_engineering", timeoutTicks = 100)
	public void stellarEngineeringSwallowsDyingSunIntoVoidAndIgnitesNewStar(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		var stellar = com.galacticpurpose.stellar.StellarEngineeringState.get(server);
		stellar.forceStageForTesting(
			com.galacticpurpose.stellar.StellarStage.DYING_RED_GIANT,
			com.galacticpurpose.stellar.NewStarSpectrum.GOLDEN_MAIN_SEQUENCE,
			server
		);

		var rm = server.getRecipeManager();
		for (String id : new String[]{
			"stellar_control_console",
			"singularity_destabilizer_coil",
			"protostar_ignition_seed"
		}) {
			helper.assertTrue(
				rm.byKey(GalacticPurpose.id(id)).isPresent(),
				"Missing Stellar Engineering recipe: " + id
			);
		}

		BlockPos consoleRel = new BlockPos(2, 2, 2);
		helper.setBlock(consoleRel, ModBlocks.STELLAR_CONTROL_CONSOLE);
		var be = helper.getBlockEntity(consoleRel);
		helper.assertTrue(be instanceof com.galacticpurpose.block.StellarControlConsoleBlockEntity,
			"Expected StellarControlConsoleBlockEntity");
		var console = (com.galacticpurpose.block.StellarControlConsoleBlockEntity) be;
		console.setItem(0, new ItemStack(ModItems.STELLAR_SINGULARITY_MATRIX));
		console.setItem(1, new ItemStack(ModItems.SINGULARITY_DESTABILIZER_COIL));
		console.setItem(2, new ItemStack(ModItems.PROTOSTAR_IGNITION_SEED));
		console.addEnergyForTesting(com.galacticpurpose.stellar.StellarEngineeringCalculator.CONSOLE_CAPACITY_RF);

		// Also verify Bridge Deck places Stellar Control Console starboard of helm
		BlockPos helmPos = com.galacticpurpose.ship.OrbitalShipCabinBuilder.helmPos(0);
		com.galacticpurpose.ship.OrbitalShipCabinBuilder.buildCabin(
			server.getLevel(com.galacticpurpose.ship.OrbitalTransitManager.ORBITAL_TRANSIT_KEY),
			0, new net.minecraft.nbt.CompoundTag(), server.registryAccess()
		);
		helper.assertTrue(
			server.getLevel(com.galacticpurpose.ship.OrbitalTransitManager.ORBITAL_TRANSIT_KEY)
				.getBlockState(helmPos.offset(1, 0, 0)).is(ModBlocks.STELLAR_CONTROL_CONSOLE),
			"Orbital Ship Bridge Deck must mount Stellar Control Console beside helm"
		);

		Player mockPlayer = helper.makeMockPlayer(GameType.SURVIVAL);
		var transitState = com.galacticpurpose.ship.OrbitalTransitState.get(server);
		var session = transitState.createSession(
			mockPlayer.getUUID(), true, ExoplanetRoute.SANCTUARY,
			net.minecraft.world.level.Level.OVERWORLD.location(), helper.absolutePos(new BlockPos(5, 2, 5)),
			1000, 100_000L, new net.minecraft.nbt.CompoundTag()
		);
		session.vantageMode = com.galacticpurpose.stellar.StellarVantageMode.DEEP_VOID_VANTAGE;

		// Stage 1: Cannot destabilize before coordinate lock
		helper.assertFalse(
			console.handleConsoleAction(server, null, session.vantageMode, com.galacticpurpose.menu.StellarControlMenu.BTN_DISABLE_STABILIZER),
			"Stabilizer override must reject before solar coordinate lock"
		);

		helper.assertTrue(
			console.handleConsoleAction(server, null, session.vantageMode, com.galacticpurpose.menu.StellarControlMenu.BTN_LOCK_SUN),
			"Lock dying Sun coordinates must succeed when Matrix, Coil, and RF are present"
		);
		helper.assertTrue(stellar.isStage1TargetLocked(), "Stage 1 solar lock flag must be armed");

		helper.assertTrue(
			console.handleConsoleAction(server, null, session.vantageMode, com.galacticpurpose.menu.StellarControlMenu.BTN_DISABLE_STABILIZER),
			"Disabling stabilizer in Deep Void must initiate Stage 1 Solar Extraction"
		);
		helper.assertTrue(console.getItem(1).isEmpty(), "Singularity Destabilizer Coil must be consumed on swallow");
		helper.assertTrue(
			console.storedRf() == com.galacticpurpose.stellar.StellarEngineeringCalculator.CONSOLE_CAPACITY_RF
				- com.galacticpurpose.stellar.StellarEngineeringCalculator.STAGE1_RF_COST,
			"Stage 1 must deduct 1,500,000 RF"
		);

		for (int i = 0; i < com.galacticpurpose.stellar.StellarEngineeringCalculator.SWALLOW_DURATION_TICKS; i++) {
			stellar.advanceActiveEvent(server);
		}
		helper.assertTrue(
			stellar.stage() == com.galacticpurpose.stellar.StellarStage.SOLAR_VOIDED_DARKNESS,
			"Completed Stage 1 swallow must transition galaxy to SOLAR_VOIDED_DARKNESS"
		);

		// Stage 2: Move session to Earth Orbit Genesis, select Cyan Exotic Star, and ignite Star Spawner
		session.vantageMode = com.galacticpurpose.stellar.StellarVantageMode.EARTH_ORBIT_GENESIS;
		stellar.selectSpectrum(com.galacticpurpose.stellar.NewStarSpectrum.CYAN_EXOTIC_STAR, server);
		helper.assertTrue(
			console.handleConsoleAction(server, null, session.vantageMode, com.galacticpurpose.menu.StellarControlMenu.BTN_IGNITE_STAR),
			"Igniting Star Spawner in Earth Orbit must initiate Stage 2 Protostar Genesis"
		);
		helper.assertTrue(console.getItem(2).isEmpty(), "Protostar Ignition Seed must be consumed on Star Spawner");
		helper.assertTrue(
			console.storedRf() == com.galacticpurpose.stellar.StellarEngineeringCalculator.CONSOLE_CAPACITY_RF
				- com.galacticpurpose.stellar.StellarEngineeringCalculator.STAGE1_RF_COST
				- com.galacticpurpose.stellar.StellarEngineeringCalculator.STAGE2_RF_COST,
			"Stage 2 must deduct 2,500,000 RF"
		);

		for (int i = 0; i < com.galacticpurpose.stellar.StellarEngineeringCalculator.GENESIS_DURATION_TICKS; i++) {
			stellar.advanceActiveEvent(server);
		}
		helper.assertTrue(
			stellar.stage() == com.galacticpurpose.stellar.StellarStage.NEW_STAR_IGNITED
				&& stellar.selectedSpectrum() == com.galacticpurpose.stellar.NewStarSpectrum.CYAN_EXOTIC_STAR,
			"Completed Stage 2 Genesis must transition to NEW_STAR_IGNITED with Cyan Exotic Star"
		);

		// Clean shared Overworld state for any subsequent tests
		transitState.removeSession(mockPlayer.getUUID());
		stellar.forceStageForTesting(
			com.galacticpurpose.stellar.StellarStage.DYING_RED_GIANT,
			com.galacticpurpose.stellar.NewStarSpectrum.GOLDEN_MAIN_SEQUENCE,
			server
		);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "earth_restoration", skyAccess = true, timeoutTicks = 80)
	public void earthWorldTerraformerRehabilitatesToSelfSustainingZeroRfEquilibrium(GameTestHelper helper) {
		ServerLevel overworld = helper.getLevel();
		MinecraftServer server = overworld.getServer();
		helper.assertTrue(
			server.getRecipeManager().byKey(GalacticPurpose.id("ark_biosphere_core")).isPresent(),
			"Missing Ark Biosphere Core crafting recipe"
		);

		var stellar = com.galacticpurpose.stellar.StellarEngineeringState.get(server);
		// Verify solar-void freezing & crop lock first
		stellar.forceStageForTesting(
			com.galacticpurpose.stellar.StellarStage.SOLAR_VOIDED_DARKNESS,
			com.galacticpurpose.stellar.NewStarSpectrum.BLUE_WHITE_STAR,
			server
		);
		BlockPos cropRel = new BlockPos(4, 2, 4);
		helper.assertTrue(
			ExoNutritionTicker.shouldBlockCropGrowth(overworld, helper.absolutePos(cropRel)),
			"Solar-void starless Earth must still block open-sky crops"
		);

		// Transition to NEW_STAR_IGNITED (0%) and build test terrain + player chest structure
		stellar.forceStageForTesting(
			com.galacticpurpose.stellar.StellarStage.NEW_STAR_IGNITED,
			com.galacticpurpose.stellar.NewStarSpectrum.BLUE_WHITE_STAR,
			server
		);
		BlockPos coarseRel = new BlockPos(2, 1, 2);
		helper.setBlock(coarseRel, Blocks.COARSE_DIRT);
		helper.setBlock(coarseRel.above(), Blocks.AIR);

		BlockPos chestRel = new BlockPos(3, 2, 2);
		helper.setBlock(chestRel, Blocks.CHEST);
		helper.setBlock(new BlockPos(3, 1, 2), ModBlocks.LEAD_CONCRETE);

		// Drive Ark Biosphere Core until Earth achieves 100% EARTH_SELF_SUSTAINING
		BlockPos bioRel = new BlockPos(5, 2, 5);
		helper.setBlock(bioRel, ModBlocks.ARK_BIOSPHERE_CORE);
		var bioBe = helper.getBlockEntity(bioRel);
		helper.assertTrue(bioBe instanceof com.galacticpurpose.block.ArkBiosphereCoreBlockEntity,
			"Expected ArkBiosphereCoreBlockEntity");
		var bio = (com.galacticpurpose.block.ArkBiosphereCoreBlockEntity) bioBe;
		bio.addEnergyForTesting(1_000_000L);

		BlockPos coarseAbs = helper.absolutePos(coarseRel);
		BlockPos bioAbs = helper.absolutePos(bioRel);
		for (int i = 0; i < 64 && !overworld.getBlockState(coarseAbs).is(Blocks.GRASS_BLOCK); i++) {
			com.galacticpurpose.stellar.EarthWorldTerraformer.tryRehabilitateAt(overworld, coarseAbs, overworld.random);
		}
		helper.assertTrue(
			overworld.getBlockState(coarseAbs).is(Blocks.GRASS_BLOCK),
			"EarthWorldTerraformer must heal exposed coarse dirt back into living grass"
		);
		helper.assertTrue(
			helper.getBlockState(chestRel).is(Blocks.CHEST)
				&& helper.getBlockState(new BlockPos(3, 1, 2)).is(ModBlocks.LEAD_CONCRETE),
			"Earth rehabilitation must strictly preserve player chests & structures"
		);

		for (int i = 0; i < 420 && stellar.stage() != com.galacticpurpose.stellar.StellarStage.EARTH_SELF_SUSTAINING; i++) {
			bio.addEnergyForTesting(10_000L);
			com.galacticpurpose.block.ArkBiosphereCoreBlockEntity.serverTick(overworld, bioAbs, overworld.getBlockState(bioAbs), bio);
			com.galacticpurpose.block.ArkBiosphereCoreBlockEntity.serverTick(overworld, bioAbs, overworld.getBlockState(bioAbs), bio);
		}
		helper.assertTrue(
			stellar.stage() == com.galacticpurpose.stellar.StellarStage.EARTH_SELF_SUSTAINING,
			"Powered Ark Biosphere Core must restore Earth to 100% EARTH_SELF_SUSTAINING"
		);

		// Verify 0 RF/t suit demand (zero unshielded damage even at terminal day) & open-sky crop revival!
		ClimateSnapshot revivedClimate = SolarInstabilityCalculator.evaluate(
			500L, 6000L, true, false, false, ModConfig.get(), stellar.stage(), stellar.earthRestorationProgress()
		);
		helper.assertTrue(
			revivedClimate.heatDamage() == 0.0f && revivedClimate.coldDamage() == 0.0f,
			"Self-sustaining Earth must eliminate outdoor hazards so armor consumes 0 RF/t"
		);
		helper.assertFalse(
			ExoNutritionTicker.shouldBlockCropGrowth(overworld, helper.absolutePos(cropRel)),
			"Self-sustaining Earth must revive natural open-sky crop & sapling growth"
		);

		stellar.forceStageForTesting(
			com.galacticpurpose.stellar.StellarStage.DYING_RED_GIANT,
			com.galacticpurpose.stellar.NewStarSpectrum.GOLDEN_MAIN_SEQUENCE,
			server
		);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "overhaul_verification", skyAccess = true, timeoutTicks = 120)
	public void builtinMarsWormholeDroneBunkerFurnitureAndBlueprintLinkPersistenceWork(GameTestHelper helper) {
		ServerLevel overworld = helper.getLevel();
		MinecraftServer server = overworld.getServer();

		// 1. Built-in galacticpurpose:mars resolves cleanly without requiring external GC5 JAR
		ServerLevel mars = com.galacticpurpose.compat.SpaceCompatManager.resolveMarsLevel(server);
		helper.assertTrue(mars != null, "Built-in galacticpurpose:mars dimension must exist and resolve");
		helper.assertTrue(com.galacticpurpose.compat.SpaceCompatManager.get().isMars(mars), "resolveMarsLevel must pass isMars()");

		// 2. Sealed Lead Concrete bunker with interior furniture (chest + machine) stays 100% SEALED
		BlockPos origin = new BlockPos(2, 2, 2);
		for (int dx = 0; dx <= 4; dx++) {
			for (int dy = 0; dy <= 4; dy++) {
				for (int dz = 0; dz <= 4; dz++) {
					boolean shell = dx == 0 || dx == 4 || dy == 0 || dy == 4 || dz == 0 || dz == 4;
					helper.setBlock(origin.offset(dx, dy, dz), shell ? ModBlocks.LEAD_CONCRETE : Blocks.AIR);
				}
			}
		}
		helper.setBlock(origin.offset(1, 1, 1), Blocks.CHEST);
		helper.setBlock(origin.offset(3, 1, 1), ModBlocks.SOLAR_TELEMETRY_MONITOR);
		BlockPos eyeAbs = helper.absolutePos(origin.offset(2, 2, 2));
		var assess = com.galacticpurpose.terraforming.RadiationShelterChecker.evaluateShelter(overworld, eyeAbs);
		helper.assertTrue(
			assess.status() == com.galacticpurpose.terraforming.RadiationShelterChecker.ShelterStatus.SEALED,
			"Sealed lead bunker with interior chests/monitors must remain SEALED, got " + assess.status()
		);
		for (int dx = 0; dx <= 4; dx++) {
			for (int dy = 0; dy <= 4; dy++) {
				for (int dz = 0; dz <= 4; dz++) {
					helper.setBlock(origin.offset(dx, dy, dz), Blocks.AIR);
				}
			}
		}

		// 3. Wormhole Cargo & Outpost Drone spawns IDLE, stores cargo stacks, and tracks bay count
		BlockPos droneSpot = helper.absolutePos(new BlockPos(8, 2, 2));
		com.galacticpurpose.entity.WormholeDroneEntity drone =
			com.galacticpurpose.entity.WormholeDroneEntity.spawnAt(overworld, droneSpot.getX() + 0.5, droneSpot.getY(), droneSpot.getZ() + 0.5, null);
		helper.assertTrue(drone != null && drone.droneMode() == com.galacticpurpose.entity.WormholeDroneEntity.MODE_IDLE,
			"Wormhole Drone must spawn in IDLE mode");
		drone.cargo().setItem(0, new ItemStack(ModBlocks.LEAD_CONCRETE, 16));
		drone.cargo().setItem(1, new ItemStack(ModBlocks.STARSHIP_CARGO_LOCKER, 1));
		helper.assertTrue(drone.cargoStackCount() == 2,
			"Wormhole Drone cargo bay must track loaded supply stacks");
		drone.discard();

		// 4. Packed Starship Blueprint preserves originDimId + originCorePos
		BlockPos linkCore = new BlockPos(12, 70, -34);
		ItemStack bp = new ItemStack(ModItems.STARSHIP_BLUEPRINT);
		com.galacticpurpose.item.StarshipBlueprintItem.writePackedState(bp, 1400, 320_000L, overworld.dimension().location(), linkCore);
		helper.assertTrue(
			overworld.dimension().location().equals(com.galacticpurpose.item.StarshipBlueprintItem.readOriginDim(bp)),
			"Packed Blueprint must preserve originDimId"
		);
		helper.assertTrue(
			linkCore.equals(com.galacticpurpose.item.StarshipBlueprintItem.readOriginCorePos(bp)),
			"Packed Blueprint must preserve originCorePos"
		);

		// 5. Verify new progression & architectural recipes loaded cleanly
		var rm = server.getRecipeManager();
		for (String id : new String[]{
			"wormhole_cargo_drone", "ignis_thermal_blade", "abyssal_harpoon",
			"starship_fuel_cell_thermium", "lead_concrete_chitin",
			"pyroclast_brick_stairs", "sanctuary_brick_slab", "starship_hull_stairs",
			"flux_cable", "superconductor_cable", "ignis_energy_cell", "quantum_energy_cell",
			"cryo_coolant_canister", "starship_workbench", "magnetosphere_tower", "mars_dust_bricks"
		}) {
			helper.assertTrue(
				rm.byKey(com.galacticpurpose.GalacticPurpose.id(id)).isPresent(),
				"Missing overhaul recipe: " + id
			);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "overhaul2_systems", skyAccess = true, timeoutTicks = 120)
	public void overhaul2CablesGroundBunkerMagnetosphereAndCryoCoolantWork(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		level.getServer().overworld().setDayTime(6000L);

		// 1. Flux Cable bridge transfers RF from SolarFluxGenerator (side) -> Cables -> BioDistiller (TOP port!)
		BlockPos genPos = new BlockPos(1, 3, 1);
		BlockPos cab1 = new BlockPos(2, 3, 1);
		BlockPos cab2 = new BlockPos(3, 3, 1);
		BlockPos distPos = new BlockPos(3, 2, 1);
		helper.setBlock(genPos.below(), Blocks.STONE);
		helper.setBlock(distPos.below(), Blocks.STONE);
		helper.setBlock(genPos, ModBlocks.SOLAR_FLUX_GENERATOR);
		helper.setBlock(cab1, ModBlocks.FLUX_CABLE);
		helper.setBlock(cab2, ModBlocks.SUPERCONDUCTOR_CABLE);
		helper.setBlock(distPos, ModBlocks.BIO_DISTILLER);

		// 2. Natural Mars Regolith floor inside Lead Concrete walls+roof must evaluate 0% leak SEALED!
		BlockPos bk = new BlockPos(6, 2, 6);
		for (int dx = 0; dx <= 4; dx++) {
			for (int dy = 0; dy <= 4; dy++) {
				for (int dz = 0; dz <= 4; dz++) {
					if (dy == 0) {
						helper.setBlock(bk.offset(dx, dy, dz), ModBlocks.MARS_REGOLITH);
					} else if (dx == 0 || dx == 4 || dy == 4 || dz == 0 || dz == 4) {
						helper.setBlock(bk.offset(dx, dy, dz), ModBlocks.LEAD_CONCRETE);
					} else {
						helper.setBlock(bk.offset(dx, dy, dz), Blocks.AIR);
					}
				}
			}
		}
		var groundAssess = RadiationShelterChecker.evaluateShelter(level, helper.absolutePos(bk.offset(2, 2, 2)));
		helper.assertTrue(
			groundAssess.isFullySealed(),
			"Lead Bunker built on natural Mars Regolith floor must be 100% SEALED, got leak=" + groundAssess.leakagePercent()
		);

		// 3. Cryo-Coolant Canister gives superior +450 cooling on WormholeCore
		helper.assertTrue(
			WormholeCoreBlockEntity.getCoolantValue(new ItemStack(ModItems.CRYO_COOLANT_CANISTER)) >= 450,
			"Cryo-Coolant Canister must deliver >= 450 cooling units"
		);

		// 3b. Creative Mode Tab must build cleanly with ZERO duplicate ItemStack entries!
		com.galacticpurpose.registry.ModItemGroups.MAIN_TAB.buildContents(
			new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(
				level.enabledFeatures(), true, level.registryAccess()
			)
		);
		helper.assertTrue(
			!com.galacticpurpose.registry.ModItemGroups.MAIN_TAB.getDisplayItems().isEmpty(),
			"Creative Mode Tab must populate items cleanly without duplicate stack crashes"
		);

		// 4. Built-in Mars Monolith builds cleanly with Martian Dust Bricks & Awakening Altar at (0, 1, -2)
		ServerLevel mars = com.galacticpurpose.compat.SpaceCompatManager.resolveMarsLevel(level.getServer());
		helper.assertTrue(mars != null, "Built-in Mars must resolve");
		BlockPos monolith = ExoplanetLandmarkBuilder.ensureMarsMonolithBuilt(mars);
		helper.assertTrue(
			mars.getBlockState(monolith.offset(0, 1, -2)).is(ModBlocks.BOSS_ALTAR),
			"Mars Monolith must place Guardian Awakening Altar for Martian Dust Leviathan"
		);

		// 5. Magnetosphere Tower placed in Mars Sector #1 (0, -420) activates dipole bit 0 when powered!
		int[] sec0 = com.galacticpurpose.terraforming.MarsMagnetosphereRules.SECTOR_COORDS[0];
		BlockPos towerPos = new BlockPos(sec0[0], 80, sec0[1]);
		mars.getChunk(towerPos.getX() >> 4, towerPos.getZ() >> 4);
		mars.setBlock(towerPos, ModBlocks.MAGNETOSPHERE_TOWER.defaultBlockState(), Block.UPDATE_ALL);
		if (mars.getBlockEntity(towerPos) instanceof com.galacticpurpose.block.MagnetosphereTowerBlockEntity towerBe) {
			try (Transaction tx = Transaction.openOuter()) {
				towerBe.energyStorage().insert(50_000L, tx);
				tx.commit();
			}
			for (int t = 0; t < 25; t++) {
				com.galacticpurpose.block.MagnetosphereTowerBlockEntity.serverTick(mars, towerPos, mars.getBlockState(towerPos), towerBe);
			}
			helper.assertTrue(towerBe.isActive(), "Powered Magnetosphere Tower in Sector #1 must become active");
		} else {
			helper.fail("Expected MagnetosphereTowerBlockEntity on Mars");
		}
		mars.setBlock(towerPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

		// 5b. Direct-section Mars chunk stage evolution fills low valleys (Y<=40/44), greens high plains & NEVER overwrites player structures!
		BlockPos testChunkOrigin = new BlockPos(160, 0, 160);
		var marsChunk = mars.getChunk(testChunkOrigin.getX() >> 4, testChunkOrigin.getZ() >> 4);
		BlockPos playerBunkerBlock = new BlockPos(164, 36, 164);
		mars.setBlock(playerBunkerBlock, ModBlocks.LEAD_CONCRETE.defaultBlockState(), Block.UPDATE_ALL);
		mars.setBlock(playerBunkerBlock.above(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
		MarsWorldTerraformer.transformChunkToStage(mars, marsChunk, 1, false);
		MarsWorldTerraformer.transformChunkToStage(mars, marsChunk, 2, false);
		helper.assertTrue(
			mars.getBlockState(playerBunkerBlock).is(ModBlocks.LEAD_CONCRETE)
				&& mars.getBlockState(playerBunkerBlock.above()).is(Blocks.CHEST),
			"Mars planetary stage evolution must NEVER flood or overwrite player blocks/chests"
		);
		// Verify cheap 3x3 crafting table recipe for Starship Blueprint is removed (must use 8-module Starship Workbench!)
		helper.assertTrue(
			level.getServer().getRecipeManager().byKey(GalacticPurpose.id("starship_blueprint")).isEmpty(),
			"Starship Blueprint must NOT be craftable in a plain 3x3 Crafting Table anymore"
		);

		BioDistillerBlockEntity distiller = helper.getBlockEntity(distPos);
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(
				distiller.energyStorage().getAmount() > 0L,
				"Flux/Superconductor Cable bridge must deliver RF from Solar Generator into Bio-Distiller top port"
			);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "overhaul3_systems", skyAccess = true, timeoutTicks = 120)
	public void overhaul3TieredFuelsMultiblocksLocalDomeAndWormholeExitWork(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		MinecraftServer server = level.getServer();
		server.overworld().setDayTime(6000L);

		// 1. Verify Earth Kerosene, Erebus Plasma, Sanctuary Aether fuel & multiblock power recipes loaded!
		var rm = server.getRecipeManager();
		for (String id : new String[]{
			"refined_kerosene_cell", "plasma_fuel_cell_ignis", "plasma_fuel_cell_abyssal",
			"plasma_fuel_cell_quantum", "aether_fuel_cell", "solar_array_core", "fuel_turbine_core"
		}) {
			helper.assertTrue(
				rm.byKey(GalacticPurpose.id(id)).isPresent(),
				"Missing Overhaul 3.0 recipe: " + id
			);
		}

		// 2. Verify 5x2x5 Solar Array multiblock assembly & high output (650 RF/t on Overworld)
		BlockPos solarCore = new BlockPos(4, 3, 4);
		BlockPos solarAbs = helper.absolutePos(solarCore);
		helper.setBlock(solarCore, ModBlocks.SOLAR_ARRAY_CORE);
		Player creativeBuilder = helper.makeMockPlayer(GameType.CREATIVE);
		for (int i = 0; i < 4; i++) {
			StructureAssemblerItem.assemblePowerMultiblock(
				level, solarAbs, creativeBuilder,
				com.galacticpurpose.power.PowerMultiblockValidator.SOLAR_ARRAY_LAYOUT,
				"block.galacticpurpose.solar_array_core"
			);
		}
		helper.assertTrue(
			com.galacticpurpose.power.PowerMultiblockValidator.validateSolarArray(level, solarAbs).valid(),
			"Assembled 5x2x5 Solar Array must pass validation"
		);

		// 3. Verify 3x3x3 Fuel Turbine multiblock assembly & tiered fuel burning
		BlockPos turbCore = new BlockPos(11, 3, 4);
		BlockPos turbAbs = helper.absolutePos(turbCore);
		helper.setBlock(turbCore, ModBlocks.FUEL_TURBINE_CORE);
		StructureAssemblerItem.assemblePowerMultiblock(
			level, turbAbs, creativeBuilder,
			com.galacticpurpose.power.PowerMultiblockValidator.FUEL_TURBINE_LAYOUT,
			"block.galacticpurpose.fuel_turbine_core"
		);
		helper.assertTrue(
			com.galacticpurpose.power.PowerMultiblockValidator.validateFuelTurbine(level, turbAbs).valid(),
			"Assembled 3x3x3 Fuel Turbine must pass validation"
		);
		var turbBe = (com.galacticpurpose.block.FuelTurbineCoreBlockEntity) level.getBlockEntity(turbAbs);
		helper.assertTrue(turbBe != null && turbBe.tryInsertFuel(new ItemStack(ModItems.REFINED_KEROSENE_CELL, 1), false),
			"Fuel Turbine must accept Earth Refined Kerosene Cell");
		helper.assertTrue(turbBe.activeRfPerTick() == 220L, "Refined Kerosene must run turbine at 220 RF/t");

		// 4. Verify 7x9x7 Magnetosphere Spire assembly + Local Base Dome shielding on Mars!
		ServerLevel mars = SpaceCompatManager.resolveMarsLevel(server);
		helper.assertTrue(mars != null, "Built-in Mars must resolve");
		int[] sec1 = com.galacticpurpose.terraforming.MarsMagnetosphereRules.SECTOR_COORDS[1];
		BlockPos spirePos = new BlockPos(sec1[0], 90, sec1[1]);
		mars.getChunk(spirePos.getX() >> 4, spirePos.getZ() >> 4);
		mars.setBlock(spirePos, ModBlocks.MAGNETOSPHERE_TOWER.defaultBlockState(), Block.UPDATE_ALL);
		for (int i = 0; i < 6; i++) {
			StructureAssemblerItem.assemblePowerMultiblock(
				mars, spirePos, creativeBuilder,
				com.galacticpurpose.power.PowerMultiblockValidator.MAGNETOSPHERE_SPIRE_LAYOUT,
				"block.galacticpurpose.magnetosphere_tower"
			);
		}
		helper.assertTrue(
			com.galacticpurpose.power.PowerMultiblockValidator.validateMagnetosphereSpire(mars, spirePos).valid(),
			"7x9x7 Magnetosphere Spire assembled via Structure Assembler must validate"
		);
		if (mars.getBlockEntity(spirePos) instanceof com.galacticpurpose.block.MagnetosphereTowerBlockEntity spireBe) {
			try (Transaction tx = Transaction.openOuter()) {
				spireBe.energyStorage().insert(200_000L, tx);
				tx.commit();
			}
			for (int t = 0; t < 25; t++) {
				com.galacticpurpose.block.MagnetosphereTowerBlockEntity.serverTick(mars, spirePos, mars.getBlockState(spirePos), spireBe);
			}
			helper.assertTrue(spireBe.isActive() && spireBe.isSpireComplete(), "Powered 7x9x7 Spire must be active & complete");
			MarsTerraformingState marsState = MarsTerraformingState.get(mars);
			helper.assertTrue(
				marsState.isPositionMagnetoShielded(spirePos.getX() + 40.0, spirePos.getZ()),
				"Powered Magnetosphere Spire must project a 96m CME-free magnetic dome (pos=" + spirePos
					+ ", mask=" + marsState.magnetosphereMask() + ", energy=" + spireBe.energyStorage().getAmount() + ")"
			);
		}
		mars.setBlock(spirePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

		// 5. Verify Wormhole Exit return transit spawns right at the Origin Wormhole sphere heading outward!
		BlockPos fakeWh = helper.absolutePos(new BlockPos(2, 18, 12));
		InterstellarShipEntity exitShip = InterstellarShipEntity.spawnForWormholeExit(
			level, fakeWh, fakeWh.getX() + 34.5, fakeWh.getY() - 10.0, fakeWh.getZ() + 0.5,
			1400, 200_000L, new net.minecraft.nbt.CompoundTag(), server.registryAccess(), level.dimension().location()
		);
		helper.assertTrue(
			exitShip.position().distanceTo(Vec3.atCenterOf(fakeWh)) <= 12.0,
			"Return transit must emerge straight OUT of Origin Wormhole sphere instead of dropping from sky!"
		);
		exitShip.discard();

		var solarBe = (com.galacticpurpose.block.SolarArrayCoreBlockEntity) level.getBlockEntity(solarAbs);
		helper.runAfterDelay(25, () -> {
			helper.assertTrue(solarBe != null && solarBe.lastOutputPerTick() >= 600L,
				"5x2x5 Solar Array must generate >= 600 RF/t under open Overworld sky");
			helper.assertTrue(turbBe.energyStorage().getAmount() > 0L,
				"3x3x3 Fuel Turbine must generate RF while burning Kerosene");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "manual_flight", skyAccess = true, timeoutTicks = 160)
	public void manualPhysicalFlightVtolBankingGravityAndRepairWork(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pad = helper.absolutePos(new BlockPos(8, 2, 8));
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				level.setBlock(pad.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
			}
		}

		InterstellarShipEntity ship = InterstellarShipEntity.spawnParked(
			level, pad.getX() + 0.5, pad.getY() + 0.05, pad.getZ() + 0.5, 0.0f, 1200, 250_000L, false
		);
		Player pilot = helper.makeMockPlayer(GameType.SURVIVAL);
		pilot.startRiding(ship, true);

		// 1. Opening throttle from PARKED engages MODE_MANUAL_FLIGHT in VTOL mode!
		ship.receiveManualPilotInput(pilot, new com.galacticpurpose.network.StarshipInputPayload(0f, 0f, 0f, 1.0f));
		helper.assertTrue(ship.shipMode() == InterstellarShipEntity.MODE_MANUAL_FLIGHT,
			"Opening throttle from parked must enter MODE_MANUAL_FLIGHT");
		helper.assertTrue(ship.isVtolModeSynced(), "Manual flight must start in VTOL mode");

		// 2. Climb off the ground cleanly with full VTOL throttle over 42 ticks
		double startY = ship.getY();
		for (int t = 0; t < 42; t++) {
			ship.receiveManualPilotInput(pilot, new com.galacticpurpose.network.StarshipInputPayload(0f, 0f, 0f, 1.0f));
			ship.tick();
		}
		helper.assertTrue(ship.getY() > startY + 3.0,
			"Full VTOL throttle must lift ship off the pad, got dy=" + (ship.getY() - startY));
		helper.assertTrue(ship.fuelUnits() < 1200, "Sustained manual thrust must consume fuel");

		// 3. Toggle vector nozzles to Cruise (0 deg), retract gear, pitch forward & bank left -> curved turn!
		ship.handlePilotAction(pilot, com.galacticpurpose.network.StarshipActionPayload.ACTION_TOGGLE_VECTOR_MODE);
		ship.handlePilotAction(pilot, com.galacticpurpose.network.StarshipActionPayload.ACTION_TOGGLE_LANDING_GEAR);
		helper.assertTrue(!ship.isVtolModeSynced() && !ship.isGearDownSynced(),
			"Vector toggle & gear toggle must switch ship into Cruise mode with gear retracting");
		float yawBeforeBank = ship.getYRot();
		for (int t = 0; t < 28; t++) {
			ship.receiveManualPilotInput(pilot, new com.galacticpurpose.network.StarshipInputPayload(0f, -1.0f, 0f, 0f));
			ship.tick();
		}
		helper.assertTrue(ship.rollDeg() < -12.0f, "Holding A must bank wings left, got roll=" + ship.rollDeg());
		float yawDelta = net.minecraft.util.Mth.wrapDegrees(ship.getYRot() - yawBeforeBank);
		helper.assertTrue(yawDelta < -6.0f,
			"Left bank in cruise must curve heading left, got dyaw=" + yawDelta);

		// 4. Cut throttle to 0% -> ship MUST sink/glide downward under real gravity (no arcade hover!)
		ship.handlePilotAction(pilot, com.galacticpurpose.network.StarshipActionPayload.ACTION_CUT_THROTTLE);
		helper.assertTrue(ship.throttle() <= 0.001f, "Throttle cutoff action must zero throttle");
		double yBeforeCut = ship.getY();
		for (int t = 0; t < 24; t++) {
			ship.receiveManualPilotInput(pilot, new com.galacticpurpose.network.StarshipInputPayload(0f, 0f, 0f, 0f));
			ship.tick();
		}
		helper.assertTrue(ship.getDeltaMovement().y < -0.02 && ship.getY() < yBeforeCut - 1.0,
			"Cutting throttle mid-air must cause ship to lose altitude under gravity, got vy="
				+ ship.getDeltaMovement().y + ", dy=" + (ship.getY() - yBeforeCut));

		// 5. Hover Mode engages physical +9° nose-up CoM balance trim!
		ship.handlePilotAction(pilot, com.galacticpurpose.network.StarshipActionPayload.ACTION_TOGGLE_HOVER_MODE);
		helper.assertTrue(ship.isHoverModeSynced(), "Hover toggle must enable Hover Mode");
		for (int t = 0; t < 45; t++) {
			ship.receiveManualPilotInput(pilot, new com.galacticpurpose.network.StarshipInputPayload(0f, 0f, 0f, 0f));
			ship.tick();
		}
		helper.assertTrue(ship.pitchDeg() >= 4.0f,
			"Hover Mode must trim nose upward (+9° CoM stance), got pitch=" + ship.pitchDeg());

		// 6. Mid-air Auto-Land finds nearest flat site & transitions smoothly into MODE_AUTO_DESCENT!
		ship.handlePilotAction(pilot, com.galacticpurpose.network.StarshipActionPayload.ACTION_ENGAGE_MANUAL_AUTO_LAND);
		helper.assertTrue(ship.shipMode() == InterstellarShipEntity.MODE_AUTO_DESCENT,
			"Mid-air Auto-Land action must transition ship into MODE_AUTO_DESCENT");

		// 7. Hull repair item values
		helper.assertTrue(InterstellarShipEntity.hullRepairAmount(new ItemStack(Items.IRON_INGOT)) == 15.0f,
			"Iron Ingot must repair 15% hull integrity");
		helper.assertTrue(InterstellarShipEntity.hullRepairAmount(new ItemStack(ModBlocks.STARSHIP_HULL_PLATING)) == 35.0f,
			"Starship Hull Plating must repair 35% hull integrity");
		helper.assertTrue(InterstellarShipEntity.hullRepairAmount(new ItemStack(ModBlocks.ARK_TITANIUM_PLATING)) == 50.0f,
			"Ark Titanium Plating must repair 50% hull integrity");

		ship.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "multiplayer_and_fixes", skyAccess = true, timeoutTicks = 180)
	public void multiplayerShipMarsWaterFixAndReactorAssemblerWork(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();

		// 1. Multi-passenger Starship seating (up to 4 crew) + distinct rotated seats + parked/launch nozzle 0 deg reset
		BlockPos pad = helper.absolutePos(new BlockPos(8, 2, 8));
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				level.setBlock(pad.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
			}
		}
		InterstellarShipEntity ship = InterstellarShipEntity.spawnParked(
			level, pad.getX() + 0.5, pad.getY() + 0.05, pad.getZ() + 0.5, 0.0f, 1600, 250_000L, false
		);
		Player pilot = helper.makeMockPlayer(GameType.SURVIVAL);
		Player copilot = helper.makeMockPlayer(GameType.SURVIVAL);
		helper.assertTrue(pilot.startRiding(ship, true), "Pilot must board seat #0");
		helper.assertTrue(copilot.startRiding(ship, true), "Co-pilot must board seat #1 on the same starship");
		helper.assertTrue(ship.getPassengers().size() == 2,
			"Starship must carry 2+ seated players simultaneously, got " + ship.getPassengers().size());
		net.minecraft.world.phys.Vec3 pos0 = ship.getPassengerRidingPosition(pilot);
		net.minecraft.world.phys.Vec3 pos1 = ship.getPassengerRidingPosition(copilot);
		helper.assertTrue(pos0.distanceTo(pos1) > 1.0,
			"Pilot and co-pilot must occupy distinct cockpit seats, got dist=" + pos0.distanceTo(pos1));

		// Put nozzles into VTOL angle via manual flight, then settle back to parked -> nozzles must stow cleanly to 0 deg!
		ship.receiveManualPilotInput(pilot, new com.galacticpurpose.network.StarshipInputPayload(0f, 0f, 0f, 1.0f));
		helper.assertTrue(ship.syncedVectorAngle() >= 65.0f, "Manual VTOL takeoff must tilt nozzles downward");
		ship.handlePilotAction(pilot, com.galacticpurpose.network.StarshipActionPayload.ACTION_CUT_THROTTLE);
		for (int t = 0; t < 75; t++) {
			ship.tick();
		}
		helper.assertTrue(ship.shipMode() == InterstellarShipEntity.MODE_PARKED && ship.syncedVectorAngle() < 2.0f,
			"Parked starship must stow vector nozzles cleanly back to 0 deg, got mode="
				+ ship.shipMode() + ", angle=" + ship.syncedVectorAngle());
		pilot.stopRiding();
		copilot.stopRiding();
		ship.discard();

		// 2. Shared multiplayer OrbitalTransitState crew session + NBT round-trip
		com.galacticpurpose.ship.OrbitalTransitState transitState = com.galacticpurpose.ship.OrbitalTransitState.get(level.getServer());
		java.util.UUID idA = java.util.UUID.randomUUID();
		java.util.UUID idB = java.util.UUID.randomUUID();
		var shared = transitState.createSharedSession(
			java.util.List.of(idA, idB), false, ExoplanetRoute.HEPHAESTUS_IV,
			Level.OVERWORLD.location(), pad, 1500, 200_000L, new net.minecraft.nbt.CompoundTag()
		);
		helper.assertTrue(transitState.getSession(idA) == shared && transitState.getSession(idB) == shared,
			"Both co-op crew members must share the exact same TransitSession and cabin slot");
		helper.assertTrue(shared.crewIds.size() == 2, "Shared TransitSession must retain both crew UUIDs");
		transitState.removeSession(shared);
		helper.assertTrue(transitState.getSession(idA) == null && transitState.getSession(idB) == null,
			"Removing shared TransitSession must clean up all crew UUID mappings");

		// 3. Aether Reactor Structure Assembler step-by-step auto-build (7x7x7)
		BlockPos reactorCore = helper.absolutePos(new BlockPos(24, 6, 8));
		for (int dy = -3; dy <= 3; dy++) {
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					level.setBlock(reactorCore.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
			}
		}
		level.setBlock(reactorCore, ModBlocks.AETHER_REACTOR_CORE.defaultBlockState(), Block.UPDATE_ALL);
		Player creativeBuilder = helper.makeMockPlayer(GameType.CREATIVE);
		for (int click = 0; click < 8; click++) {
			com.galacticpurpose.item.StructureAssemblerItem.assembleAetherReactor(level, reactorCore, creativeBuilder);
		}
		var reactorCheck = com.galacticpurpose.reactor.AetherReactorValidator.validate(level, reactorCore);
		helper.assertTrue(reactorCheck.valid(),
			"Structure Assembler must assemble a valid 7x7x7 Aether Reactor, missing="
				+ reactorCheck.missingBlockKey() + " @(" + reactorCheck.relX() + "," + reactorCheck.relY() + "," + reactorCheck.relZ() + ")");

		// 4. Mars Terraforming fixes: Polar Ice hills must NOT become floating water mountains;
		//    floating vaults above seaLevel must NOT leave dry water-walled pits; walled bunkers stay dry!
		net.minecraft.world.level.chunk.LevelChunk testChunk = level.getChunk(99, 99);
		int baseX = 99 << 4;
		int baseZ = 99 << 4;
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				for (int y = 26; y <= 60; y++) {
					level.setBlock(new BlockPos(baseX + lx, y, baseZ + lz),
						y < 30 ? ModBlocks.MARS_IRON_OXIDE_STONE.defaultBlockState()
							: (y == 30 ? ModBlocks.MARS_REGOLITH.defaultBlockState() : Blocks.AIR.defaultBlockState()),
						Block.UPDATE_CLIENTS);
				}
			}
		}
		// 4a. Polar ice hill at (2, 2) rising to Y=55 (11 blocks above Stage 2 seaLevel=44)
		for (int y = 30; y <= 52; y++) {
			level.setBlock(new BlockPos(baseX + 2, y, baseZ + 2), ModBlocks.MARS_IRON_OXIDE_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
		level.setBlock(new BlockPos(baseX + 2, 53, baseZ + 2), ModBlocks.MARS_PERMAFROST.defaultBlockState(), Block.UPDATE_CLIENTS);
		level.setBlock(new BlockPos(baseX + 2, 54, baseZ + 2), ModBlocks.MARS_PERMAFROST.defaultBlockState(), Block.UPDATE_CLIENTS);
		level.setBlock(new BlockPos(baseX + 2, 55, baseZ + 2), Blocks.ICE.defaultBlockState(), Block.UPDATE_CLIENTS);

		// 4b. Floating vault roof at (7..9, 54, 7..9) hovering 10 blocks above seaLevel=44 over open Mars valley
		for (int vx = 7; vx <= 9; vx++) {
			for (int vz = 7; vz <= 9; vz++) {
				level.setBlock(new BlockPos(baseX + vx, 54, baseZ + vz), ModBlocks.LEAD_CONCRETE.defaultBlockState(), Block.UPDATE_CLIENTS);
			}
		}

		// 4c. Walled sealed bunker at (12..14, 31..48, 12..14)
		for (int bx = 12; bx <= 14; bx++) {
			for (int bz = 12; bz <= 14; bz++) {
				for (int by = 30; by <= 48; by++) {
					boolean edge = bx == 12 || bx == 14 || bz == 12 || bz == 14 || by == 30 || by == 48;
					level.setBlock(new BlockPos(baseX + bx, by, baseZ + bz),
						edge ? ModBlocks.LEAD_CONCRETE.defaultBlockState() : Blocks.AIR.defaultBlockState(),
						Block.UPDATE_CLIENTS);
				}
			}
		}

		com.galacticpurpose.terraforming.MarsWorldTerraformer.transformChunkToStage(level, testChunk, 2, false);

		// Verify Polar Ice hill melted cleanly with ZERO water above seaLevel=44!
		helper.assertTrue(level.getBlockState(new BlockPos(baseX + 2, 55, baseZ + 2)).isAir(),
			"Polar ice cap above seaLevel must melt to AIR, not floating water!");
		helper.assertTrue(!level.getBlockState(new BlockPos(baseX + 2, 54, baseZ + 2)).is(Blocks.WATER),
			"Polar permafrost above seaLevel must thaw to terrain/grass, never water! Got "
				+ level.getBlockState(new BlockPos(baseX + 2, 54, baseZ + 2)));

		// Verify ocean & seabed filled cleanly underneath floating vault (NO dry square pit!)
		helper.assertTrue(level.getBlockState(new BlockPos(baseX + 8, 44, baseZ + 8)).is(Blocks.WATER),
			"Open sea underneath a floating vault/overhang must fill cleanly with water up to seaLevel=44!");
		helper.assertTrue(!level.getBlockState(new BlockPos(baseX + 8, 30, baseZ + 8)).is(ModBlocks.MARS_REGOLITH),
			"Submerged seabed under floating vault must convert Mars regolith into lakebed sediment!");

		// Verify walled player bunker stayed bone-dry!
		helper.assertTrue(level.getBlockState(new BlockPos(baseX + 13, 44, baseZ + 13)).isAir(),
			"Walled player bunker interior at seaLevel must remain bone-dry!");

		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "shipyard_backpack_coop", skyAccess = true, timeoutTicks = 220)
	public void coopProgressionBackpackShipyardAndDeconflictedLandingWork(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();

		// 1. World-shared co-op progression: unlocking a milestone for Player A immediately unlocks for Player B!
		var prog = com.galacticpurpose.progression.PlayerProgressionState.get(level.getServer());
		java.util.UUID pA = java.util.UUID.randomUUID();
		java.util.UUID pB = java.util.UUID.randomUUID();
		prog.grantFlag(pA, com.galacticpurpose.progression.MissionProgress.BIT_BOSS_IGNIS);
		helper.assertTrue(
			(prog.getFlags(pB) & com.galacticpurpose.progression.MissionProgress.BIT_BOSS_IGNIS) != 0,
			"World-shared co-op progression must sync milestones unlocked by Player A directly to Player B!"
		);

		// 2. 3-Tier Expedition Backpack: anti-nesting, container persistence, upgrade preservation, and Suit RF auto-feed!
		ItemStack tier1 = new ItemStack(ModItems.EXPEDITION_BACKPACK);
		helper.assertTrue(com.galacticpurpose.item.ExpeditionBackpackItem.isDisallowedInside(tier1),
			"Backpacks must forbid nesting another backpack inside");
		helper.assertTrue(com.galacticpurpose.item.ExpeditionBackpackItem.isDisallowedInside(new ItemStack(Items.SHULKER_BOX)),
			"Backpacks must forbid nesting Shulker Boxes inside");

		net.minecraft.core.NonNullList<ItemStack> bagContents = net.minecraft.core.NonNullList.withSize(27, ItemStack.EMPTY);
		bagContents.set(0, new ItemStack(Items.DIAMOND, 12));
		ItemStack chargedCell = new ItemStack(ModItems.LEAD_ENERGY_CELL);
		team.reborn.energy.api.base.SimpleEnergyItem.setStoredEnergyUnchecked(chargedCell, 100_000L);
		bagContents.set(1, chargedCell);
		com.galacticpurpose.item.ExpeditionBackpackItem.saveContents(tier1, bagContents);

		// Verify Tier 2 Cargo Backpack preserves contents on upgrade & automatically feeds Suit RF shield!
		ItemStack tier2 = new ItemStack(ModItems.CARGO_BACKPACK);
		tier2.set(net.minecraft.core.component.DataComponents.CONTAINER,
			tier1.get(net.minecraft.core.component.DataComponents.CONTAINER));
		var loadedT2 = com.galacticpurpose.item.ExpeditionBackpackItem.loadContents(tier2, 45);
		helper.assertTrue(loadedT2.get(0).is(Items.DIAMOND) && loadedT2.get(0).getCount() == 12,
			"Upgraded Cargo Backpack must preserve stored items from Tier 1");
		Player suitUser = helper.makeMockPlayer(GameType.SURVIVAL);
		suitUser.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(ModItems.THERMAL_CHESTPLATE));
		suitUser.getInventory().setItem(3, tier2);
		boolean poweredFromBag = com.galacticpurpose.item.SuitEnergyHelper.tryConsumeShieldEnergy(
			suitUser, com.galacticpurpose.item.SuitEnergyHelper.HazardMode.OVERWORLD_CRITICAL, 20
		);
		helper.assertTrue(poweredFromBag,
			"Tier 2 Cargo Backpack must automatically feed RF from internal energy cells to the equipped suit!");

		// 3. 9x6x9 Multiblock Starship Shipyard: assemble with Structure Assembler -> fabricate physical ship -> auto-service -> deconstruct!
		BlockPos consolePos = helper.absolutePos(new BlockPos(10, 2, 16));
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -10; dz <= 2; dz++) {
				for (int dy = 0; dy <= 7; dy++) {
					level.setBlock(consolePos.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
				}
				level.setBlock(consolePos.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
			}
		}
		Direction facing = Direction.SOUTH; // back = NORTH (extends -Z)
		level.setBlock(
			consolePos,
			ModBlocks.STARSHIP_WORKBENCH.defaultBlockState().setValue(com.galacticpurpose.block.StarshipWorkbenchBlock.FACING, facing),
			Block.UPDATE_ALL
		);
		// Place natural terrain obstruction (dirt + leaves) inside the 9x6x9 footprint to prove 1-click Creative assembly clears it!
		level.setBlock(consolePos.offset(-4, 0, -4), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
		level.setBlock(consolePos.offset(0, 2, -4), Blocks.OAK_LEAVES.defaultBlockState(), Block.UPDATE_ALL);
		Player creative = helper.makeMockPlayer(GameType.CREATIVE);
		com.galacticpurpose.item.StructureAssemblerItem.assembleShipyard(level, consolePos, facing, creative);
		var shipyardCheck = com.galacticpurpose.power.PowerMultiblockValidator.validateShipyard(level, consolePos, facing);
		helper.assertTrue(shipyardCheck.valid(),
			"1-click Structure Assembler must clear foliage/terrain in Creative and build a valid 9x6x9 Shipyard, missing=" + shipyardCheck.expectedBlockKey());

		com.galacticpurpose.block.StarshipWorkbenchBlockEntity shipyardBe =
			(com.galacticpurpose.block.StarshipWorkbenchBlockEntity) level.getBlockEntity(consolePos);
		helper.assertTrue(shipyardBe != null, "Starship Workbench must have StarshipWorkbenchBlockEntity");
		// Verify Shipyard Perimeter Rim Power Conduction (cable touching outer side rim feeds the console!)
		BlockPos rimCablePos = consolePos.offset(-5, 0, -4);
		level.setBlock(rimCablePos, ModBlocks.FLUX_CABLE.defaultBlockState(), Block.UPDATE_ALL);
		var rimCable = (com.galacticpurpose.block.FluxCableBlockEntity) level.getBlockEntity(rimCablePos);
		helper.assertTrue(rimCable != null, "Perimeter Flux Cable must exist");
		try (var tx = net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.openOuter()) {
			rimCable.energyStorage().insert(12_000L, tx);
			tx.commit();
		}
		for (int t = 0; t < 4; t++) {
			com.galacticpurpose.block.StarshipWorkbenchBlockEntity.serverTick(level, consolePos, level.getBlockState(consolePos), shipyardBe);
		}
		helper.assertTrue(shipyardBe.storedEnergy() > 0L,
			"Flux Cable touching the 9x9 Shipyard rim must feed RF directly into the Shipyard Console!");
		level.setBlock(rimCablePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

		shipyardBe.addEnergyForTesting(180_000L);
		shipyardBe.setItem(0, new ItemStack(ModBlocks.REINFORCED_VIEWPORT_GLASS, 2));
		shipyardBe.setItem(1, new ItemStack(ModBlocks.STARSHIP_HULL_PLATING, 8));
		shipyardBe.setItem(2, new ItemStack(ModBlocks.SOLAR_TELEMETRY_MONITOR, 1));
		shipyardBe.setItem(3, new ItemStack(ModBlocks.STARSHIP_HELM, 1));
		shipyardBe.setItem(4, new ItemStack(ModBlocks.SUIT_CHARGER, 1));
		shipyardBe.setItem(5, new ItemStack(ModBlocks.STARSHIP_CARGO_LOCKER, 2));
		shipyardBe.setItem(6, new ItemStack(ModBlocks.STARSHIP_THRUSTER_BLOCK, 4));
		shipyardBe.setItem(7, new ItemStack(ModItems.STARSHIP_FUEL_CELL, 2));
		helper.assertTrue(shipyardBe.tryStartFabrication(null), "Powered 9x6x9 Shipyard with 8 modules must start fabrication!");

		for (int t = 0; t <= com.galacticpurpose.block.StarshipWorkbenchBlockEntity.FABRICATION_TICKS + 4; t++) {
			com.galacticpurpose.block.StarshipWorkbenchBlockEntity.serverTick(level, consolePos, level.getBlockState(consolePos), shipyardBe);
		}
		BlockPos padCenter = shipyardBe.padCenterPos();
		var spawnedShips = level.getEntitiesOfClass(
			InterstellarShipEntity.class, new net.minecraft.world.phys.AABB(padCenter.above()).inflate(5.0)
		);
		helper.assertTrue(spawnedShips.size() == 1,
			"Completed Shipyard welding must physically spawn 1 Horizon Lander directly on the bay pad, got " + spawnedShips.size());
		InterstellarShipEntity builtShip = spawnedShips.get(0);

		// Verify Drydock Auto-Service repairs hull & recharges RF of the parked ship
		shipyardBe.addEnergyForTesting(40_000L);
		long energyBefore = builtShip.energyStored();
		for (int t = 0; t < 25; t++) {
			com.galacticpurpose.block.StarshipWorkbenchBlockEntity.serverTick(level, consolePos, level.getBlockState(consolePos), shipyardBe);
		}
		helper.assertTrue(builtShip.energyStored() > energyBefore,
			"Shipyard drydock auto-service must recharge parked starship RF!");

		// 4. Smart De-Conflicted Multi-Ship Landings + Launch-Origin Anchor Memory
		var secondSite = com.galacticpurpose.ship.StarshipLandingCalculator.findDeconflictedLandingSite(
			level, padCenter.getX(), padCenter.getZ(), true
		);
		double sep = Math.hypot(secondSite.x() + 0.5 - builtShip.getX(), secondSite.z() + 0.5 - builtShip.getZ());
		helper.assertTrue(sep >= com.galacticpurpose.ship.StarshipLandingCalculator.MIN_SHIP_SEPARATION - 1.0,
			"Second arriving starship must de-conflict >= 26 blocks away from parked ship, got sep=" + sep);

		var transitState = com.galacticpurpose.ship.OrbitalTransitState.get(level.getServer());
		transitState.setDimensionLaunchAnchor(Level.OVERWORLD.location(), padCenter);
		helper.assertTrue(padCenter.equals(transitState.getDimensionLaunchAnchor(Level.OVERWORLD.location())),
			"OrbitalTransitState must remember planet launch origin anchor coordinates!");

		// Verify physical deconstruction in Survival
		helper.assertTrue(builtShip.deconstructShip(null), "Deconstructing parked ship must succeed");
		helper.assertTrue(!builtShip.isAlive(), "Deconstructed ship must be removed from world");

		helper.succeed();
	}

	private static void buildWormholeFrame(GameTestHelper helper, BlockPos corePos) {
		WormholeMultiblockValidator.buildStructure(helper.getLevel(), helper.absolutePos(corePos), WormholeTier.PERSONAL);
	}
}
