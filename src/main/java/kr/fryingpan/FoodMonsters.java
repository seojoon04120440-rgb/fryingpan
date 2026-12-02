package kr.fryingpan;

import java.util.EnumMap;
import java.util.Map;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

/** 식재료 몬스터 종류와 등록 */
public final class FoodMonsters {
	public enum Kind {
		// 이름, 폭, 높이, 체력, 공격력, 속도, 방어력, 넉백 저항
		TOMATO("angry_tomato", 0.8F, 0.95F, 16, 4, 0.30, 0, 0.0),
		CHILI("chili_pepper", 0.6F, 1.35F, 14, 5, 0.35, 0, 0.0),
		ONION("onion_soldier", 0.8F, 1.45F, 28, 6, 0.27, 2, 0.1),
		BROCCOLI("broccoli_brute", 1.0F, 2.1F, 60, 9, 0.23, 6, 0.6),
		PUMPKIN("pumpkin_king", 1.6F, 2.3F, 280, 12, 0.26, 10, 1.0);

		public final String id;
		private final float width;
		private final float height;
		private final double health;
		private final double attack;
		private final double speed;
		private final double armor;
		private final double sturdy;

		Kind(String id, float width, float height, double health, double attack, double speed, double armor,
				double sturdy) {
			this.id = id;
			this.width = width;
			this.height = height;
			this.health = health;
			this.attack = attack;
			this.speed = speed;
			this.armor = armor;
			this.sturdy = sturdy;
		}

		/** 쓰러뜨리면 나오는 식재료 */
		ItemStack drop() {
			return new ItemStack(switch (this) {
				case TOMATO -> KitchenFoods.TOMATO;
				case CHILI -> KitchenFoods.CHILI;
				case ONION -> KitchenFoods.ONION;
				case BROCCOLI -> KitchenFoods.BROCCOLI;
				case PUMPKIN -> Items.PUMPKIN;
			});
		}
	}

	private static final Map<Kind, EntityType<FoodMonsterEntity>> TYPES = new EnumMap<>(Kind.class);

	private FoodMonsters() {
	}

	static void register() {
		for (Kind kind : Kind.values()) {
			RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, FryingPanMod.id(kind.id));
			EntityType<FoodMonsterEntity> type = Registry.register(Registries.ENTITY_TYPE, key,
					EntityType.Builder.<FoodMonsterEntity>create(FoodMonsterEntity::new, SpawnGroup.MONSTER)
							.dimensions(kind.width, kind.height)
							.eyeHeight(kind.height * 0.75F)
							.maxTrackingRange(8)
							.build(key));
			TYPES.put(kind, type);
			FabricDefaultAttributeRegistry.register(type, HostileEntity.createHostileAttributes()
					.add(EntityAttributes.MAX_HEALTH, kind.health)
					.add(EntityAttributes.ATTACK_DAMAGE, kind.attack)
					.add(EntityAttributes.MOVEMENT_SPEED, kind.speed)
					.add(EntityAttributes.ARMOR, kind.armor)
					.add(EntityAttributes.KNOCKBACK_RESISTANCE, kind.sturdy)
					.add(EntityAttributes.FOLLOW_RANGE, 40.0)
					.add(EntityAttributes.STEP_HEIGHT, 1.0));
		}
	}

	public static EntityType<FoodMonsterEntity> type(Kind kind) {
		return TYPES.get(kind);
	}

	static Kind kind(EntityType<?> type) {
		// 생성자에서도 부르므로 등록 이름으로 찾는다.
		String path = Registries.ENTITY_TYPE.getId(type).getPath();
		for (Kind kind : Kind.values()) {
			if (kind.id.equals(path)) {
				return kind;
			}
		}
		return Kind.TOMATO;
	}
}
