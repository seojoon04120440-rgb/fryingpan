package com.forearm_saw_gauntlet.registry;

import com.forearm_saw_gauntlet.ForearmSawGauntletMod;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.particle.DefaultParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModParticles {
	public static final DefaultParticleType SAW_SPARK = create("saw_spark");
	public static final DefaultParticleType STEAM_PUFF = create("steam_puff");

	private ModParticles() {
	}

	private static DefaultParticleType create(String name) {
		return Registry.register(Registries.PARTICLE_TYPE, ForearmSawGauntletMod.id(name), FabricParticleTypes.simple(true));
	}

	public static void register() {
	}
}
