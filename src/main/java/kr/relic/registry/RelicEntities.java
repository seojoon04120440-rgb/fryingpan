package kr.relic.registry;

import kr.relic.RelicMod;
import kr.relic.spawn.EmbeddedBladeEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

/** 엔티티 */
public final class RelicEntities {
	/** 바위 거치대에 꽂힌 미지의 검 */
	public static EntityType<EmbeddedBladeEntity> EMBEDDED_BLADE;

	private RelicEntities() {
	}

	public static void register() {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, RelicMod.id("embedded_blade"));
		EMBEDDED_BLADE = Registry.register(Registries.ENTITY_TYPE, key,
				EntityType.Builder.<EmbeddedBladeEntity>create(EmbeddedBladeEntity::new, SpawnGroup.MISC)
						.dimensions(0.9F, 1.9F).maxTrackingRange(10).trackingTickInterval(20).build(key));
	}
}
