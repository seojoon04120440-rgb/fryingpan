package kr.telekinesis.registry;

import kr.telekinesis.TelekinesisMod;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.particle.DefaultParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModParticles {
	/** 보라색 염동 스파크 (발광, 클라이언트에서 색을 입힘). */
	public static final DefaultParticleType PSY_SPARK = FabricParticleTypes.simple(true);

	private ModParticles() {
	}

	public static void register() {
		Registry.register(Registries.PARTICLE_TYPE, TelekinesisMod.id("psy_spark"), PSY_SPARK);
	}
}
