package kr.fryingpan;

import java.util.Set;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.random.Random;

/** 주방 무기를 들고 동물을 잡으면 원래 전리품에 더해 전용 식재료가 나온다. */
final class KitchenDrops {
	private static final Set<EntityType<?>> SEAFOOD = Set.of(EntityType.SQUID, EntityType.GLOW_SQUID,
			EntityType.COD, EntityType.SALMON, EntityType.PUFFERFISH, EntityType.TROPICAL_FISH);

	static final float THREAD_CHANCE = 0.6F;
	private static final float THREAD_LOOTING = 0.1F;

	private KitchenDrops() {
	}

	static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity.isBaby() || !(entity.getWorld() instanceof ServerWorld world)) {
				return;
			}
			// 화상처럼 때린 사람이 없는 마무리는 마지막으로 때린 사람의 몫
			Entity killer = source.getAttacker() != null ? source.getAttacker() : entity.getAttacker();
			if (!(killer instanceof PlayerEntity player)) {
				return;
			}
			// 토스트 폭발로 쓰러뜨리면 가끔 구운 식빵이 나온다. (그때 무엇을 들고 있든)
			if (source.isOf(ToastSkills.TOAST) && !(entity instanceof PlayerEntity)
					&& world.random.nextFloat() < ToastConfig.TOAST_DROP_CHANCE) {
				world.spawnEntity(new ItemEntity(world, entity.getX(), entity.getY() + 0.5, entity.getZ(),
						new ItemStack(KitchenFoods.CRISPY_GOLDEN_TOAST)));
			}
			ItemStack weapon = player.getMainHandStack();
			// 마녀를 잡으면 가끔 마녀의 붉은 실이 나온다. (저주인형 재료)
			if (entity.getType() == EntityType.WITCH && world.random.nextFloat() < THREAD_CHANCE
					+ THREAD_LOOTING * KitchenEnchants.level(weapon, Enchantments.LOOTING)) {
				world.spawnEntity(new ItemEntity(world, entity.getX(), entity.getY() + 0.5, entity.getZ(),
						new ItemStack(KitchenMaterials.WITCH_THREAD)));
			}
			boolean shears = weapon.isOf(FryingPanMod.KITCHEN_SHEARS);
			Item drop = shears ? snipped(entity.getType(), world.random) : drop(weapon, entity.getType());
			if (drop != null) {
				int looting = KitchenEnchants.level(weapon, Enchantments.LOOTING);
				// 주방 가위는 손질이 꼼꼼해서 하나가 더 나올 때가 있다.
				int extra = shears && world.random.nextFloat() < ShearsConfig.BONUS_DROP_CHANCE ? 1 : 0;
				ItemStack stack = new ItemStack(drop, 1 + world.random.nextInt(looting + 1) + extra);
				world.spawnEntity(new ItemEntity(world, entity.getX(), entity.getY() + 0.5, entity.getZ(), stack));
			}
		});
	}

	/** 주방 가위는 다른 무기가 손질하는 동물을 모두 손질한다. 양은 둘 중 하나. */
	private static Item snipped(EntityType<?> type, Random random) {
		if (type == EntityType.PIG) {
			return KitchenFoods.RAW_PORK_CUTLET;
		}
		if (type == EntityType.COW || type == EntityType.MOOSHROOM) {
			return KitchenFoods.TRIMMED_PRIME_BEEF;
		}
		if (type == EntityType.CHICKEN) {
			return KitchenFoods.PREPPED_CHICKEN_DRUMSTICK;
		}
		if (type == EntityType.SHEEP) {
			return random.nextBoolean() ? KitchenFoods.WHIPPED_MERINGUE_BATTER : KitchenFoods.MARINATED_RAW_SKEWER;
		}
		if (type == EntityType.RABBIT) {
			return KitchenFoods.WHIPPED_MERINGUE_BATTER;
		}
		return SEAFOOD.contains(type) ? KitchenFoods.MARINATED_RAW_SKEWER : null;
	}

	private static Item drop(ItemStack weapon, EntityType<?> type) {
		if (weapon.isOf(FryingPanMod.MEAT_TENDERIZER)) {
			return type == EntityType.PIG ? KitchenFoods.RAW_PORK_CUTLET : null;
		}
		if (weapon.isOf(FryingPanMod.CHINESE_CLEAVER)) {
			return type == EntityType.COW || type == EntityType.MOOSHROOM ? KitchenFoods.TRIMMED_PRIME_BEEF : null;
		}
		if (weapon.isOf(FryingPanMod.FRYING_PAN)) {
			return type == EntityType.CHICKEN ? KitchenFoods.PREPPED_CHICKEN_DRUMSTICK : null;
		}
		if (weapon.isOf(FryingPanMod.HAND_MIXER)) {
			return type == EntityType.SHEEP || type == EntityType.RABBIT ? KitchenFoods.WHIPPED_MERINGUE_BATTER : null;
		}
		if (weapon.isOf(FryingPanMod.SAUCE_BOTTLES)) {
			return type == EntityType.SHEEP || SEAFOOD.contains(type) ? KitchenFoods.MARINATED_RAW_SKEWER : null;
		}
		return null;
	}
}
