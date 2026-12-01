package kr.fryingpan;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

/** 보스 등록 */
public final class KitchenBoss {
	public static EntityType<MadChefEntity> MAD_CHEF;

	private KitchenBoss() {
	}

	static void register() {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, FryingPanMod.id("mad_chef"));
		MAD_CHEF = Registry.register(Registries.ENTITY_TYPE, key,
				EntityType.Builder.<MadChefEntity>create(MadChefEntity::new, SpawnGroup.MONSTER)
						.dimensions(0.6F, 1.95F)
						.eyeHeight(1.74F)
						.maxTrackingRange(10)
						.build(key));
		FabricDefaultAttributeRegistry.register(MAD_CHEF, MadChefEntity.attributes());
	}
}
