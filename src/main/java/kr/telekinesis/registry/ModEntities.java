package kr.telekinesis.registry;

import kr.telekinesis.TelekinesisMod;
import kr.telekinesis.entity.TelekineticToolEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModEntities {
	public static final EntityType<TelekineticToolEntity> TELEKINETIC_TOOL = FabricEntityTypeBuilder
			.<TelekineticToolEntity>create(SpawnGroup.MISC, TelekineticToolEntity::new)
			.dimensions(EntityDimensions.fixed(0.5f, 0.5f))
			.trackRangeChunks(8)
			.trackedUpdateRate(1)
			.forceTrackedVelocityUpdates(true)
			.fireImmune()
			.disableSummon()
			.build();

	private ModEntities() {
	}

	public static void register() {
		Registry.register(Registries.ENTITY_TYPE, TelekinesisMod.id("telekinetic_tool"), TELEKINETIC_TOOL);
	}
}
