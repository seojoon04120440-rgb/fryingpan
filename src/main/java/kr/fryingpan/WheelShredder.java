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
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/** F: 초고속 휠 셰레더. 둘레와 앞의 적을 아홉 번 연달아 베고, 마지막에 크게 베어 날린다. */
public final class WheelShredder {
	private static final int GHOSTS = 3;
	private static final float GHOST_SIZE = 1.1F;

	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		int age;
		final List<DisplayEntity.ItemDisplayEntity> wheels = new ArrayList<>();
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private WheelShredder() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(WheelShredder::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CASTS.values().forEach(WheelShredder::clear);
			CASTS.clear();
		});
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !WheelSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player)) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.PIZZA_WHEEL);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.wheel_shred_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.PIZZA_WHEEL, WheelConfig.SHRED_COOLDOWN
				- WheelConfig.SHRED_ENCHANT_COOLDOWN * KitchenEnchants.level(stack, KitchenEnchants.SHRED_MASTER));
		WheelSkills.cancel(player);
		player.stopUsingItem();
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		CASTS.put(player.getUuid(), cast);
		for (int i = 0; i < GHOSTS; i++) {
			cast.wheels.add(GiantPins.spawnProp(world, player.getPos().add(0.0, 1.0, 0.0), 0.0F,
					PizzaWheelItem.ghost(), GHOST_SIZE));
		}
		orbit(cast);
		WheelSkills.refresh(player);
		WheelSkills.send(player, WheelAnim.SHRED);
		player.sendMessage(Text.translatable("message.fryingpan.wheel_shred").formatted(Formatting.GOLD,
				Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.BLOCK_GRINDSTONE_USE, 1.5F, 2.0F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 0.8F, 1.8F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 멈춘다.
			if (owner.isRemoved() || owner.getWorld() != cast.world || !WheelSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				clear(cast);
				WheelSkills.refresh(owner);
			}
		}
	}

	private static void clear(Cast cast) {
		cast.wheels.forEach(GiantPins::remove);
		cast.wheels.clear();
		PizzaWheelItem.setLook(cast.stack, PizzaWheelItem.IDLE);
	}

	/** 세 개의 휠이 몸 둘레를 돌며 앞을 찍는다. */
	private static void orbit(Cast cast) {
		PlayerEntity owner = cast.owner;
		for (int i = 0; i < cast.wheels.size(); i++) {
			double angle = cast.age * 0.75 + i * Math.PI * 2.0 / GHOSTS;
			double radius = 1.7 + 0.5 * Math.sin(cast.age * 0.9 + i * 2.0);
			DisplayEntity.ItemDisplayEntity wheel = cast.wheels.get(i);
			wheel.setPosition(owner.getX() + Math.cos(angle) * radius,
					owner.getY() + 0.9 + 0.35 * Math.sin(cast.age * 0.6 + i * 2.1),
					owner.getZ() + Math.sin(angle) * radius);
			// 날의 면이 도는 방향을 따라 선다.
			GiantPins.pose(wheel, new Quaternionf().rotationY((float) -angle + (float) Math.PI / 2.0F)
					.rotateX(cast.age * 1.3F), GHOST_SIZE);
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		if (age >= WheelConfig.FINISH_TICK) {
			finish(cast);
			return false;
		}
		if (age <= WheelConfig.SHRED_TICKS) {
			orbit(cast);
			if (age % WheelConfig.SHRED_INTERVAL == 0) {
				shred(cast, age);
			}
		} else if (age == WheelConfig.SHRED_TICKS + 1) { // 마지막 일격 직전에 휠을 거둔다.
			cast.wheels.forEach(GiantPins::remove);
			cast.wheels.clear();
			ShearSkills.play(world, owner.getPos(), SoundEvents.ITEM_TRIDENT_RETURN, 1.2F, 1.4F);
		}
		return true;
	}

	/** 몸 둘레와 정면 부채꼴 안의, 보이는 적 */
	private static List<LivingEntity> targets(Cast cast, double around, double front) {
		PlayerEntity owner = cast.owner;
		List<LivingEntity> found = new ArrayList<>(ShearSkills.front(cast.world, owner, front, WheelConfig.SHRED_ANGLE));
		for (LivingEntity target : Targets.find(cast.world, owner,
				owner.getBoundingBox().expand(around, 1.0, around), true)) {
			double distance = Math.hypot(target.getX() - owner.getX(), target.getZ() - owner.getZ());
			if (!found.contains(target) && ShearSkills.mayHit(owner, target)
					&& distance <= around + target.getWidth() / 2.0) {
				found.add(target);
			}
		}
		return found;
	}

	private static void shred(Cast cast, int age) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		float damage = WheelConfig.SHRED_DAMAGE + WheelConfig.SHRED_STACK * WheelSkills.stacks(owner)
				+ WheelConfig.SHRED_ENCHANT * KitchenEnchants.level(cast.stack, KitchenEnchants.SHRED_MASTER);
		boolean hit = false;
		for (LivingEntity target : targets(cast, WheelConfig.SHRED_AROUND, WheelConfig.SHRED_FRONT)) {
			if (!WheelSkills.slice(world, owner, cast.stack, target, damage)) {
				continue;
			}
			hit = true;
			if (target.isAlive()) {
				Stuns.stun(world, target, WheelConfig.SHRED_STUN);
			}
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.3, 0.3, 0.3, 0.0);
			world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.3, 0.35, 0.3, 0.4);
		}
		Vec3d front = owner.getEyePos().add(owner.getRotationVector().multiply(1.8)).add(0.0, -0.4, 0.0);
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, front.x, front.y, front.z, 10, 0.7, 0.4, 0.7, 0.5);
		ShearSkills.play(world, owner.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.8F, 1.5F + age * 0.012F);
		if (hit) {
			ShearSkills.play(world, front, SoundEvents.BLOCK_GRINDSTONE_USE, 0.7F, 1.9F);
			HitFeel.shake(owner, 0.35F);
		}
	}

	private static void finish(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		for (LivingEntity target : targets(cast, WheelConfig.SHRED_AROUND + 0.5, WheelConfig.FINISH_RANGE)) {
			Stuns.free(target); // 날려 보내야 하니 묶인 것을 푼다.
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, owner, cast.stack, target, WheelConfig.FINISH_DAMAGE) || !target.isAlive()) {
				continue;
			}
			PizzaSkills.bleed(world, owner, target, WheelConfig.FINISH_BLEED);
			Vec3d away = target.getPos().subtract(owner.getPos());
			Strikes.knockback(world, owner, cast.stack, target, WheelConfig.FINISH_KNOCKBACK, away.x, away.z);
		}
		Vec3d front = owner.getEyePos().add(owner.getRotationVector().multiply(2.0)).add(0.0, -0.4, 0.0);
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, front.x, front.y, front.z, 8, 1.2, 0.5, 1.2, 0.0);
		world.spawnParticles(ParticleTypes.CRIT, front.x, front.y, front.z, 50, 1.0, 0.5, 1.0, 0.8);
		world.spawnParticles(CleaverFx.RED, front.x, front.y, front.z, 30, 1.0, 0.4, 1.0, 0.0);
		ShearSkills.play(world, front, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.6F, 0.8F);
		ShearSkills.play(world, front, SoundEvents.BLOCK_ANVIL_PLACE, 0.7F, 1.7F);
		HitFeel.shake(owner, 1.4F);
	}
}
