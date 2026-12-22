package com.kinetic_ripper.registry;

import com.kinetic_ripper.KineticRipperMod;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.particle.DefaultParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModParticles {
	public static final DefaultParticleType RIPPER_SPARK = create("ripper_spark");
	public static final DefaultParticleType SAW_SWIRL = create("saw_swirl");
	public static final DefaultParticleType STEAM_PUFF = create("steam_puff");

	private ModParticles() {
	}

	private static DefaultParticleType create(String name) {
		return Registry.register(Registries.PARTICLE_TYPE, KineticRipperMod.id(name), FabricParticleTypes.simple(true));
	}

	public static void register() {
	}
}
