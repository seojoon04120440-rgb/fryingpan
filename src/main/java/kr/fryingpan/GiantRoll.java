package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 좌클릭: 대왕 밀대가 앞으로 굴러가며 지나가는 길의 모두를 한 번씩 때린다. */
final class GiantRoll {
	private static final float LENGTH = 2.2F;
	private static final float GIRTH = 1.6F;
	private static final double RADIUS = 0.4;

	private static final class Roll {
		PlayerEntity owner;
		ServerWorld world;
		DisplayEntity.ItemDisplayEntity pin;
		Vec3d forward;
		Vec3d ground; // 밀대 바로 아래 바닥 위치
		ItemStack weapon; // 굴린 순간의 밀대 (인챈트 확인용)
		float length;
		double halfWidth;
		int duration;
		int age;
		final Set<UUID> hit = new HashSet<>();
	}

	private static final List<Roll> ROLLS = new ArrayList<>();
	private static final Map<UUID, Integer> READY_AT = new HashMap<>();

	private GiantRoll() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> ROLLS.removeIf(roll -> !step(roll)));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ROLLS.clear();
			READY_AT.clear();
		});
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !player.isAlive() || player.isSpectator()
				|| !player.getMainHandStack().isOf(FryingPanMod.ROLLING_PIN)) {
			return;
		}
		int now = world.getServer().getTicks();
		if (now < READY_AT.getOrDefault(player.getUuid(), 0)) {
			return;
		}
		READY_AT.put(player.getUuid(), now + PinConfig.ROLL_COOLDOWN);

		Roll roll = new Roll();
		roll.owner = player;
		roll.world = world;
		roll.weapon = player.getMainHandStack().copy();
		float scale = 1.0F + PinConfig.GIANT_SCALE * KitchenEnchants.level(roll.weapon, KitchenEnchants.GIANT);
		roll.length = LENGTH * scale;
		roll.halfWidth = PinConfig.ROLL_HALF_WIDTH * scale;
		roll.duration = PinConfig.ROLL_TICKS
				+ PinConfig.LONG_ROLL_TICKS * KitchenEnchants.level(roll.weapon, KitchenEnchants.LONG_ROLL);
		float yaw = player.getYaw();
		roll.forward = new Vec3d(-MathHelper.sin(yaw * MathHelper.RADIANS_PER_DEGREE), 0.0,
				MathHelper.cos(yaw * MathHelper.RADIANS_PER_DEGREE));
		roll.ground = player.getPos().add(roll.forward);
		if (GiantPins.isSolid(world, roll.ground.x, roll.ground.y + 0.1, roll.ground.z)) {
			roll.ground = player.getPos(); // 벽에 붙어 있으면 발밑에서 시작
		}
		roll.pin = GiantPins.spawn(world, roll.ground.add(0.0, RADIUS, 0.0), yaw, roll.length, GIRTH);
		ROLLS.add(roll);

		player.swingHand(Hand.MAIN_HAND, true);
		world.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.PLAYERS, 1.0F, 0.6F);
	}

	/** 한 틱 전진. 끝났으면 false. */
	private static boolean step(Roll roll) {
		if (roll.age++ >= roll.duration || roll.owner.isRemoved() || !roll.owner.isAlive()
				|| roll.owner.getWorld() != roll.world || roll.pin.isRemoved()) {
			GiantPins.remove(roll.pin);
			return false;
		}
		ServerWorld world = roll.world;
		Vec3d next = roll.ground.add(roll.forward.multiply(PinConfig.ROLL_SPEED));
		double y = next.y;
		if (GiantPins.isSolid(world, next.x, y + 0.1, next.z)) {
			y = Math.floor(y + 0.1) + 1.0; // 한 칸 턱은 넘고
			if (GiantPins.isSolid(world, next.x, y + 0.1, next.z)) {
				GiantPins.remove(roll.pin); // 벽에는 멈춘다
				return false;
			}
		} else if (!GiantPins.isSolid(world, next.x, y - 0.1, next.z)) {
			y = Math.floor(y - 0.1); // 낭떠러지는 한 칸씩 내려간다
		}
		roll.ground = new Vec3d(next.x, y, next.z);
		roll.pin.setPosition(next.x, y + RADIUS, next.z);
		GiantPins.roll(roll.pin, (float) (roll.age * PinConfig.ROLL_SPEED / RADIUS), roll.length, GIRTH);

		world.spawnParticles(ParticleTypes.POOF, next.x, y + 0.15, next.z, 6, 0.8, 0.05, 0.8, 0.02);
		if (roll.age % 3 == 0) {
			world.playSound(null, next.x, y, next.z,
					SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.PLAYERS, 0.8F, 0.5F);
		}
		hit(roll);
		return true;
	}

	private static void hit(Roll roll) {
		Vec3d center = roll.ground;
		Vec3d forward = roll.forward;
		Box area = new Box(center, center).expand(roll.halfWidth + 1.0, 1.5, roll.halfWidth + 1.0);
		for (LivingEntity target : Targets.find(roll.world, roll.owner, area, false)) {
			double dx = target.getX() - center.x;
			double dz = target.getZ() - center.z;
			double ahead = dx * forward.x + dz * forward.z;
			double side = dz * forward.x - dx * forward.z;
			double half = target.getWidth() / 2.0;
			if (Math.abs(ahead) > 0.8 + half || Math.abs(side) > roll.halfWidth + half
					|| !roll.hit.add(target.getUuid())) {
				continue;
			}
			if (Strikes.hit(roll.world, roll.owner, roll.weapon, target, PinConfig.ROLL_DAMAGE)) {
				Strikes.knockback(roll.world, roll.owner, roll.weapon, target,
						PinConfig.ROLL_KNOCKBACK, forward.x, forward.z);
				int sticky = KitchenEnchants.level(roll.weapon, KitchenEnchants.STICKY);
				if (sticky > 0) {
					target.addStatusEffect(new StatusEffectInstance(
							StatusEffects.SLOWNESS, PinConfig.STICKY_SLOW_TICKS, sticky));
				}
			}
		}
	}
}
