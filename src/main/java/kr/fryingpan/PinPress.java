package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** F 특수공격 "납작 프레스": 조준한 곳에 초대형 밀대가 떨어져 모두를 납작하게 누른다. */
final class PinPress {
	private static final float LENGTH = 2.8F;
	private static final float GIRTH = 2.6F;
	private static final double RADIUS = 0.6;
	private static final double HEIGHT = 7.0;
	private static final int FALL_TICKS = 10;
	private static final int REMOVE_AT = 24;

	private static final class Press {
		PlayerEntity owner;
		ServerWorld world;
		DisplayEntity.ItemDisplayEntity pin;
		Vec3d ground;
		ItemStack weapon;
		int age;
	}

	private static final List<Press> PRESSES = new ArrayList<>();
	private static final Map<UUID, Integer> READY_AT = new HashMap<>();

	private PinPress() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> PRESSES.removeIf(press -> !step(press)));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			PRESSES.clear();
			READY_AT.clear();
		});
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !player.isAlive() || player.isSpectator()
				|| !player.getMainHandStack().isOf(FryingPanMod.ROLLING_PIN)) {
			return;
		}
		int now = world.getServer().getTicks();
		int readyAt = READY_AT.getOrDefault(player.getUuid(), 0);
		if (now < readyAt) {
			player.sendMessage(Text.translatable("message.fryingpan.cooldown", (readyAt - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		READY_AT.put(player.getUuid(), now + PinConfig.PRESS_COOLDOWN);
		SkillCooldowns.start(player, FryingPanMod.ROLLING_PIN, PinConfig.PRESS_COOLDOWN);

		// 조준한 지점에서 살짝 앞으로 당긴 뒤 바닥을 찾는다.
		Vec3d aim = player.raycast(PinConfig.PRESS_RANGE, 1.0F, false).getPos()
				.subtract(player.getRotationVector().multiply(0.3));
		double y = aim.y;
		for (int i = 0; i < 16 && !GiantPins.isSolid(world, aim.x, y - 0.1, aim.z); i++) {
			y = Math.ceil(y - 0.1) - 1.0;
		}

		Press press = new Press();
		press.owner = player;
		press.world = world;
		press.ground = new Vec3d(aim.x, y, aim.z);
		press.weapon = player.getMainHandStack().copy();
		float length = LENGTH * (1.0F + PinConfig.GIANT_SCALE
				* KitchenEnchants.level(press.weapon, KitchenEnchants.GIANT));
		press.pin = GiantPins.spawn(world, press.ground.add(0.0, RADIUS + HEIGHT, 0.0), player.getYaw(), length, GIRTH);
		PRESSES.add(press);

		player.swingHand(Hand.MAIN_HAND, true);
		KitchenMotion.send(player, KitchenMotion.PIN_PRESS);
		player.sendMessage(Text.translatable("message.fryingpan.press").formatted(Formatting.GOLD), true);
		world.playSound(null, aim.x, y, aim.z,
				SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.PLAYERS, 1.0F, 0.5F);
	}

	private static boolean step(Press press) {
		if (++press.age >= REMOVE_AT || press.pin.isRemoved() || press.owner.isRemoved()
				|| press.owner.getWorld() != press.world) {
			GiantPins.remove(press.pin);
			return false;
		}
		if (press.age <= FALL_TICKS) {
			double fallen = (double) press.age / FALL_TICKS;
			Vec3d ground = press.ground;
			press.pin.setPosition(ground.x, ground.y + RADIUS + HEIGHT * (1.0 - fallen * fallen), ground.z);
			if (press.age == FALL_TICKS) {
				impact(press);
			}
		}
		return true;
	}

	private static void impact(Press press) {
		ServerWorld world = press.world;
		Vec3d at = press.ground;
		double radius = PinConfig.PRESS_RADIUS
				+ PinConfig.GIANT_PRESS_RADIUS * KitchenEnchants.level(press.weapon, KitchenEnchants.GIANT);
		int sticky = KitchenEnchants.level(press.weapon, KitchenEnchants.STICKY);
		int slowTicks = PinConfig.PRESS_SLOW_TICKS + PinConfig.STICKY_SLOW_TICKS * sticky;
		world.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 1.2F, 0.5F);
		world.playSound(null, at.x, at.y, at.z, SoundEvents.BLOCK_WOOD_BREAK, SoundCategory.PLAYERS, 2.0F, 0.5F);
		// 밀가루가 사방으로 퍼진다.
		world.spawnParticles(ParticleTypes.CLOUD, at.x, at.y + 0.3, at.z, 120, 1.6, 0.2, 1.6, 0.12);
		world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 3, 1.0, 0.2, 1.0, 0.0);

		for (LivingEntity target : Targets.find(world, press.owner,
				new Box(at, at).expand(radius, 3.0, radius), false)) {
			double dx = target.getX() - at.x;
			double dz = target.getZ() - at.z;
			if (dx * dx + dz * dz > radius * radius) {
				continue;
			}
			if (Strikes.hit(world, press.owner, press.weapon, target, PinConfig.PRESS_DAMAGE)) {
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, slowTicks, 3));
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, slowTicks, 0));
				target.setVelocity(0.0, -0.5, 0.0);
				target.velocityModified = true;
			}
		}
	}
}
