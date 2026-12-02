package kr.fryingpan;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Arm;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/** 화염 방사: 전방 원뿔 범위를 태우고, 떨어진 생고기를 익힌다. */
final class TorchFlame {
	/** 불꽃을 쬐면 익는 음식 */
	private static final Map<Item, Item> COOKED = Map.of(
			Items.BEEF, Items.COOKED_BEEF,
			Items.PORKCHOP, Items.COOKED_PORKCHOP,
			Items.CHICKEN, Items.COOKED_CHICKEN,
			Items.MUTTON, Items.COOKED_MUTTON,
			Items.RABBIT, Items.COOKED_RABBIT,
			Items.COD, Items.COOKED_COD,
			Items.SALMON, Items.COOKED_SALMON);

	/** 바닥의 생고기가 불꽃을 쬔 시간 */
	private static final Map<ItemEntity, Integer> HEAT = new WeakHashMap<>();

	private TorchFlame() {
	}

	/** 익힌 결과. 익힐 수 없는 아이템이면 null */
	private static Item cooked(Item raw) {
		Item own = KitchenFoods.torched(raw);
		return own != null ? own : COOKED.get(raw);
	}

	static void tick(ServerWorld world, PlayerEntity player, ItemStack torch, int elapsed) {
		if (player.getItemCooldownManager().isCoolingDown(torch)) {
			player.stopUsingItem();
			return;
		}
		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVector();
		if (player.isSubmergedInWater()) {
			if (elapsed % 10 == 0) {
				play(world, player, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.5F, 1.4F);
			}
			return;
		}
		double range = TorchConfig.FLAME_RANGE
				+ TorchConfig.NOZZLE_RANGE * KitchenEnchants.level(torch, KitchenEnchants.LONG_NOZZLE);

		spray(world, player, eye, look, range);
		if (elapsed % 4 == 0) {
			play(world, player, SoundEvents.BLOCK_FIRE_AMBIENT, 1.4F, 1.6F);
		}
		if (elapsed % 10 == 0) {
			play(world, player, SoundEvents.ENTITY_BLAZE_SHOOT, 0.25F, 1.5F);
		}
		if (elapsed % TorchConfig.FLAME_INTERVAL == 0) {
			burn(world, player, torch, eye, look, range);
		}
		if (elapsed % 2 == 0) { // 떨어진 아이템 검색은 두 틱에 한 번
			cookDrops(world, player, eye, look, range);
		}
	}

	private static void spray(ServerWorld world, PlayerEntity player, Vec3d eye, Vec3d look, double range) {
		double yaw = Math.toRadians(player.getYaw());
		int side = player.getMainArm() == Arm.RIGHT ? 1 : -1;
		// 노즐 끝: 눈보다 조금 앞, 아래, 든 손 쪽
		Vec3d nozzle = eye.add(look.multiply(0.9))
				.add(-Math.cos(yaw) * 0.25 * side, -0.25, -Math.sin(yaw) * 0.25 * side);
		Vec3d direction = eye.add(look.multiply(range)).subtract(nozzle).normalize();
		Random random = player.getRandom();
		double speed = range * 0.065;
		for (int i = 0; i < 4; i++) {
			// 개수 0 으로 보내면 뒤의 세 값이 날아가는 방향이 된다.
			world.spawnParticles(ParticleTypes.FLAME, nozzle.x, nozzle.y, nozzle.z, 0,
					direction.x + random.nextGaussian() * 0.16,
					direction.y + random.nextGaussian() * 0.16,
					direction.z + random.nextGaussian() * 0.16,
					speed * (0.7 + random.nextDouble() * 0.5));
		}
		for (int i = 0; i < 1; i++) {
			world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, nozzle.x, nozzle.y, nozzle.z, 0,
					direction.x + random.nextGaussian() * 0.05,
					direction.y + random.nextGaussian() * 0.05,
					direction.z + random.nextGaussian() * 0.05,
					speed * 0.45);
		}
	}

	/** pos 가 불꽃 원뿔 안에 있는지. size 는 대상의 크기 여유분 */
	private static boolean inCone(Vec3d eye, Vec3d look, double range, Vec3d pos, double size) {
		Vec3d to = pos.subtract(eye);
		double along = to.dotProduct(look);
		if (along < 0.0 || along > range + size) {
			return false;
		}
		double spread = 0.3 + along * Math.tan(Math.toRadians(TorchConfig.FLAME_ANGLE));
		return to.subtract(look.multiply(along)).length() <= spread + size;
	}

	private static Box reach(Vec3d eye, double range) {
		return new Box(eye, eye).expand(range + 1.5);
	}

	private static void burn(ServerWorld world, PlayerEntity player, ItemStack torch,
			Vec3d eye, Vec3d look, double range) {
		int heat = KitchenEnchants.level(torch, KitchenEnchants.HIGH_HEAT);
		for (LivingEntity target : Targets.find(world, player, reach(eye, range), true)) {
			if (target.isFireImmune() || target.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)
					|| !inCone(eye, look, range, target.getBoundingBox().getCenter(), target.getWidth() / 2.0)
					|| (target instanceof PlayerEntity other && !player.shouldDamagePlayer(other))) {
				continue;
			}
			// 죽는 순간 불이 붙어 있어야 구운 고기가 나오므로, 피해보다 불을 먼저 붙인다.
			target.setOnFireFor(TorchConfig.FLAME_BURN_SECONDS + TorchConfig.HEAT_BURN_SECONDS * heat);
			Vec3d velocity = target.getVelocity();
			if (Strikes.hit(world, player, torch, target, TorchConfig.FLAME_DAMAGE + TorchConfig.HEAT_DAMAGE * heat)
					&& KitchenEnchants.level(torch, net.minecraft.enchantment.Enchantments.KNOCKBACK) == 0) {
				target.setVelocity(velocity); // 불꽃에 밀려 사거리 밖으로 나가지 않게
				target.velocityModified = true;
			}
		}
	}

	private static void cookDrops(ServerWorld world, PlayerEntity player, Vec3d eye, Vec3d look, double range) {
		for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, reach(eye, range), ItemEntity::isAlive)) {
			if (cooked(item.getStack().getItem()) == null
					|| !inCone(eye, look, range, item.getPos(), 0.25)
					|| !player.canSee(item)) {
				continue;
			}
			int heat = HEAT.merge(item, 2, Integer::sum);
			if (heat % 6 == 0) {
				world.spawnParticles(ParticleTypes.SMOKE, item.getX(), item.getY() + 0.3, item.getZ(),
						4, 0.1, 0.1, 0.1, 0.01);
			}
			if (heat >= TorchConfig.COOK_TICKS) {
				cook(world, item);
			}
		}
	}

	/** 떨어진 생고기를 익힌 고기로 바꾼다. 해당 음식이 아니면 아무 일도 없다. */
	static void cook(ServerWorld world, ItemEntity item) {
		Item cooked = cooked(item.getStack().getItem());
		if (cooked == null) {
			return;
		}
		item.setStack(new ItemStack(cooked, item.getStack().getCount()));
		HEAT.remove(item);
		world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, item.getX(), item.getY() + 0.3, item.getZ(),
				5, 0.1, 0.1, 0.1, 0.01);
		world.playSound(null, item.getX(), item.getY(), item.getZ(),
				SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.PLAYERS, 0.5F, 1.8F);
	}

	private static void play(ServerWorld world, PlayerEntity player, net.minecraft.sound.SoundEvent sound,
			float volume, float pitch) {
		world.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
	}
}
