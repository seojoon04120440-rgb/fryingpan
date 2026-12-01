package kr.fryingpan;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/** 주방 의뢰: 서빙 벨로 손님을 부르고, 음식을 배달해 단골 등급을 올린다. */
public final class Orders {
	/** 배달한 뒤, 돌려보낸 뒤에 다음 손님이 올 때까지 */
	public static final int SERVE_WAIT = 20 * 30;
	public static final int DISMISS_WAIT = 20 * 90;
	private static final float VIP_CHANCE = 0.15F;

	public static EntityType<CustomerEntity> CUSTOMER;
	public static AttachmentType<KitchenRank> RANK;

	/** 주문할 수 있는 음식: 필요한 등급, 최대 개수, 한 개의 값(코인) */
	private record Dish(Item item, int rank, int most, float worth) {
	}

	private Orders() {
	}

	static void register() {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, FryingPanMod.id("customer"));
		CUSTOMER = Registry.register(Registries.ENTITY_TYPE, key,
				EntityType.Builder.<CustomerEntity>create(CustomerEntity::new, SpawnGroup.MISC)
						.dimensions(0.6F, 1.95F)
						.eyeHeight(1.74F)
						.maxTrackingRange(8)
						.build(key));
		FabricDefaultAttributeRegistry.register(CUSTOMER, MobEntity.createMobAttributes()
				.add(EntityAttributes.MOVEMENT_SPEED, 0.25)
				.add(EntityAttributes.KNOCKBACK_RESISTANCE, 1.0));
		RANK = AttachmentRegistry.<KitchenRank>builder().persistent(KitchenRank.CODEC).copyOnDeath()
				.buildAndRegister(FryingPanMod.id("kitchen_rank"));
	}

	public static KitchenRank rank(ServerPlayerEntity player) {
		return player.getAttachedOrElse(RANK, KitchenRank.NEW);
	}

	static void setRank(ServerPlayerEntity player, KitchenRank rank) {
		player.setAttached(RANK, rank);
	}

	static void delay(ServerPlayerEntity player, int ticks) {
		long now = player.getServerWorld().getServer().getOverworld().getTime();
		setRank(player, new KitchenRank(rank(player).served(), now + ticks));
	}

	private static List<Dish> menu() {
		return List.of(
				new Dish(Items.BREAD, 0, 4, 0.8F), new Dish(Items.COOKED_BEEF, 0, 3, 1.0F),
				new Dish(Items.COOKED_CHICKEN, 0, 3, 1.0F), new Dish(Items.COOKED_PORKCHOP, 0, 3, 1.0F),
				new Dish(Items.BAKED_POTATO, 0, 4, 0.7F), new Dish(Items.APPLE, 0, 3, 1.0F),
				new Dish(KitchenFoods.TOMATO, 0, 3, 1.2F), new Dish(Items.PUMPKIN_PIE, 1, 2, 2.0F),
				new Dish(KitchenFoods.CRISPY_TONKATSU, 1, 2, 3.5F), new Dish(KitchenFoods.JUICY_CUBE_STEAK, 1, 2, 3.5F),
				new Dish(KitchenFoods.GOLDEN_CRISPY_CHICKEN, 1, 2, 3.0F),
				new Dish(KitchenFoods.CHARGRILLED_SAUCE_SKEWER, 1, 2, 3.0F),
				new Dish(KitchenFoods.SWEET_MERINGUE_COOKIE, 1, 3, 2.0F), new Dish(Items.CAKE, 2, 1, 7.0F),
				new Dish(KitchenFoods.SPICY_TOMATO_STEW, 2, 1, 6.0F), new Dish(KitchenFoods.VEGGIE_MEDLEY, 2, 1, 6.0F),
				new Dish(KitchenFoods.CRISPY_GOLDEN_TOAST, 2, 2, 3.0F), new Dish(Items.GOLDEN_CARROT, 3, 3, 2.5F));
	}

	/** 등급에 맞는 주문 하나를 만든다. 등급이 높을수록 가짓수가 늘고 보상이 커진다. */
	static void compose(CustomerEntity customer, ServerPlayerEntity caller, Random random) {
		int level = rank(caller).level();
		boolean vip = level >= 1 && random.nextFloat() < VIP_CHANCE;
		List<Dish> choices = new ArrayList<>(menu().stream().filter(dish -> dish.rank() <= level).toList());
		if (level >= 3) { // 높은 등급에서는 쉬운 주문이 빠진다.
			choices.removeIf(dish -> dish.rank() == 0);
		}
		int kinds = level >= 4 ? 3 : level >= 2 ? 2 : level == 1 ? 1 + random.nextInt(2) : 1;
		List<ItemStack> wanted = new ArrayList<>();
		float worth = 0.0F;
		for (int i = 0; i < kinds && !choices.isEmpty(); i++) {
			Dish dish = choices.remove(random.nextInt(choices.size()));
			int count = 1 + random.nextInt(dish.most());
			wanted.add(new ItemStack(dish.item(), count));
			worth += dish.worth() * count;
		}
		int coins = Math.max(2, MathHelper.ceil(worth * (1.0F + 0.1F * level) * (vip ? 2.0F : 1.0F)));
		int persona = vip ? CustomerEntity.VIP : random.nextInt(2);
		customer.take(caller.getUuid(), persona, wanted, coins);
	}

	/** 서빙 벨: 손님이 없으면 새로 부르고, 있으면 이 자리로 다시 부른다. */
	static boolean call(ServerPlayerEntity player, Vec3d at) {
		ServerWorld world = player.getServerWorld();
		List<? extends CustomerEntity> waiting = world.getEntitiesByType(CUSTOMER,
				customer -> player.getUuid().equals(customer.caller()) && !customer.isLeaving());
		world.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.PLAYERS, 1.5F, 1.6F);
		if (!waiting.isEmpty()) {
			waiting.get(0).refreshPositionAndAngles(at.x, at.y, at.z, player.getYaw() + 180.0F, 0.0F);
			player.sendMessage(Text.translatable("order.fryingpan.moved"), true);
			return true;
		}
		long left = rank(player).nextCall() - world.getServer().getOverworld().getTime();
		if (left > 0 && left <= DISMISS_WAIT) {
			player.sendMessage(Text.translatable("order.fryingpan.wait", (left + 19) / 20).formatted(Formatting.RED), true);
			return false;
		}
		CustomerEntity customer = CUSTOMER.create(world, SpawnReason.EVENT);
		if (customer == null) {
			return false;
		}
		float yaw = player.getYaw() + 180.0F;
		customer.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0.0F);
		customer.setHeadYaw(yaw);
		customer.setBodyYaw(yaw);
		compose(customer, player, world.random);
		world.spawnEntity(customer);
		world.spawnParticles(ParticleTypes.POOF, at.x, at.y + 1.0, at.z, 20, 0.3, 0.6, 0.3, 0.02);
		player.sendMessage(Text.translatable("order.fryingpan.new", customer.getDisplayName()).formatted(Formatting.GOLD), false);
		return true;
	}

	/** 배달 보상. 등급이 오르면 축하 선물을 더 준다. */
	static void reward(ServerPlayerEntity player, int coins) {
		KitchenRank before = rank(player);
		long now = player.getServerWorld().getServer().getOverworld().getTime();
		KitchenRank after = new KitchenRank(before.served() + 1, now + SERVE_WAIT);
		setRank(player, after);
		give(player, new ItemStack(KitchenRewards.COIN, coins));
		if (coins >= 3) {
			give(player, new ItemStack(Items.EMERALD, coins / 3));
		}
		player.addExperience(coins * 5);
		player.sendMessage(Text.translatable("order.fryingpan.served", coins, after.served()).formatted(Formatting.GREEN), false);
		if (after.level() > before.level()) {
			for (ItemStack gift : gifts(after.level())) {
				give(player, gift);
			}
			player.sendMessage(Text.translatable("order.fryingpan.promoted",
					Text.translatable("rank.fryingpan." + after.level())).formatted(Formatting.GOLD, Formatting.BOLD), false);
			player.getServerWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.PLAYERS, 1.0F, 1.0F);
		}
	}

	private static List<ItemStack> gifts(int level) {
		return switch (level) {
			case 1 -> List.of(new ItemStack(KitchenMaterials.CHROME_INGOT, 6));
			case 2 -> List.of(new ItemStack(KitchenMaterials.KITCHEN_CORE));
			case 3 -> List.of(new ItemStack(Items.DIAMOND, 5), new ItemStack(KitchenMaterials.EMBER_CRYSTAL, 6));
			default -> List.of(new ItemStack(KitchenMaterials.KITCHEN_CORE, 3),
					new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2), new ItemStack(Items.NETHERITE_SCRAP, 2));
		};
	}

	private static void give(ServerPlayerEntity player, ItemStack stack) {
		player.getInventory().offerOrDrop(stack);
	}

	/** 서빙 벨을 허공에 쓰면 지금 등급을 알려 준다. */
	static void report(ServerPlayerEntity player) {
		KitchenRank rank = rank(player);
		int level = rank.level();
		Text name = Text.translatable("rank.fryingpan." + level);
		player.sendMessage(level + 1 < KitchenRank.STEPS.length
				? Text.translatable("order.fryingpan.rank", name, rank.served(), KitchenRank.STEPS[level + 1] - rank.served())
				: Text.translatable("order.fryingpan.rank_max", name, rank.served()), false);
	}
}
