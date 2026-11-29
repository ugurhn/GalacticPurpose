package com.galacticpurpose.registry;

import com.galacticpurpose.GalacticPurpose;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Custom lightweight glow particles for starship plasma plumes, atmospheric re-entry embers,
 * radiation sparks, and Sanctuary aether motes.
 */
public final class ModParticles {
	public static final SimpleParticleType PLASMA_PLUME = register("plasma_plume", FabricParticleTypes.simple(true));
	public static final SimpleParticleType REENTRY_EMBER = register("reentry_ember", FabricParticleTypes.simple(true));
	public static final SimpleParticleType RADIATION_SPARK = register("radiation_spark", FabricParticleTypes.simple(false));
	public static final SimpleParticleType AETHER_MOTE = register("aether_mote", FabricParticleTypes.simple(false));

	private ModParticles() {
	}

	private static SimpleParticleType register(String id, SimpleParticleType type) {
		return Registry.register(BuiltInRegistries.PARTICLE_TYPE, GalacticPurpose.id(id), type);
	}

	public static void register() {
		// Triggers static initialization.
	}
}
