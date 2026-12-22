package com.kinetic_ripper.registry;

import com.kinetic_ripper.KineticRipperMod;
import com.kinetic_ripper.entity.GrappleHookEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModEntities {
	public static final EntityType<GrappleHookEntity> GRAPPLE_HOOK = Registry.register(
			Registries.ENTITY_TYPE,
			KineticRipperMod.id("grapple_hook"),
			FabricEntityTypeBuilder.<GrappleHookEntity>create(SpawnGroup.MISC, GrappleHookEntity::new)
					.dimensions(EntityDimensions.fixed(0.3f, 0.3f))
					.trackRangeBlocks(96)
					.trackedUpdateRate(1)
					.forceTrackedVelocityUpdates(true)
					.disableSaving()
					.disableSummon()
					.fireImmune()
					.build());

	private ModEntities() {
	}

	public static void register() {
	}
}
