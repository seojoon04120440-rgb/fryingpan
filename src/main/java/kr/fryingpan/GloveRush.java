package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** F: 2.5초 동안 분홍 주먹을 쏟아붓고, 마지막에 크게 터뜨린다. */
public final class GloveRush {
	/** 앞으로 날아가는 주먹 잔상 */
	private static final class Fist {
		Entity entity;
		Vec3d velocity;
		int age;
	}

	private static final class Rush {
		PlayerEntity player;
		ServerWorld world;
		ItemStack gloves;
		int start;
		int hits;
		final List<Fist> fists = new ArrayList<>();
	}

	private static final Map<UUID, Rush> ACTIVE = new HashMap<>();
	private static final Map<UUID, Integer> READY_AT = new HashMap<>();
	/** 난타의 타격을 주는 동안 true */
	private static boolean hitting;

	private GloveRush() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(GloveRush::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			ACTIVE.values().forEach(GloveRush::clear);
			ACTIVE.clear();
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> READY_AT.clear());
	}

	static boolean isHitting() {
		return hitting;
	}

	public static boolean isRushing(PlayerEntity player) {
		Rush rush = ACTIVE.get(player.getUuid());
		return rush != null && rush.player == player;
	}

	static void tryStart(PlayerEntity player) {
		ItemStack gloves = player.getMainHandStack();
		if (!(player.getWorld() instanceof ServerWorld world) || !player.isAlive() || player.isSpectator()
				|| !gloves.isOf(FryingPanMod.RUBBER_GLOVES) || isRushing(player)) {
			return;
		}
		int now = world.getServer().getTicks();
		int ready = READY_AT.getOrDefault(player.getUuid(), 0);
		if (now < ready) {
			player.sendMessage(Text.translatable("message.fryingpan.rush_wait", (ready - now + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		int cooldown = GloveConfig.RUSH_COOLDOWN - GloveConfig.RUSH_MASTER_TICKS
				* KitchenEnchants.level(gloves, KitchenEnchants.RUSH_MASTER);
		READY_AT.put(player.getUuid(), now + cooldown);
		SkillCooldowns.start(player, FryingPanMod.RUBBER_GLOVES, cooldown, true);
		player.stopUsingItem();
		Rush rush = new Rush();
		rush.player = player;
		rush.world = world;
		rush.gloves = gloves;
		rush.start = now;
		ACTIVE.put(player.getUuid(), rush);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, GloveConfig.RUSH_TICKS, 2));
		player.sendMessage(Text.translatable("message.fryingpan.rush").formatted(Formatting.LIGHT_PURPLE), true);
		GloveFx.send(player, GloveAnim.RUSH, true);
		GloveFx.play(world, player, SoundEvents.ENTITY_BREEZE_CHARGE, 1.0F, 1.6F);
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		Iterator<Rush> iterator = ACTIVE.values().iterator();
		List<Rush> finished = new ArrayList<>();
		while (iterator.hasNext()) {
			Rush rush = iterator.next();
			PlayerEntity player = rush.player;
			if (player.isRemoved() || !player.isAlive() || player.getWorld() != rush.world || player.isSpectator()
					|| player.getMainHandStack() != rush.gloves || TongsSkills.isHeld(player)) {
				clear(rush);
				iterator.remove();
				GloveFx.send(player, GloveAnim.STOP, true);
				continue;
			}
			int elapsed = now - rush.start;
			moveFists(rush);
			while (rush.hits < GloveConfig.RUSH_HITS
					&& elapsed >= GloveConfig.RUSH_WINDUP + (int) (rush.hits * GloveConfig.RUSH_INTERVAL)) {
				barrage(rush);
				rush.hits++;
			}
			if (elapsed >= GloveConfig.RUSH_TICKS) {
				finished.add(rush);
				clear(rush);
				iterator.remove();
			}
		}
		finished.forEach(GloveRush::finish);
	}

	/** 한 번의 연타 */
	private static void barrage(Rush rush) {
		PlayerEntity player = rush.player;
		ServerWorld world = rush.world;
		ItemStack gloves = rush.gloves;
		for (LivingEntity target : targets(rush, GloveConfig.RUSH_RANGE, GloveConfig.RUSH_ANGLE)) {
			DamageSource source = world.getDamageSources().playerAttack(player);
			float bonus = EnchantmentHelper.getDamage(world, gloves, target, source, GloveConfig.RUSH_HIT_DAMAGE)
					- GloveConfig.RUSH_HIT_DAMAGE;
			float amount = GloveConfig.RUSH_HIT_DAMAGE + bonus * GloveConfig.RUSH_ENCHANT_SHARE;
			target.timeUntilRegen = 0;
			hitting = true;
			boolean damaged;
			try {
				damaged = target.damage(world, source, amount);
			} finally {
				hitting = false;
			}
			if (damaged) {
				EnchantmentHelper.onTargetDamaged(world, target, source, gloves);
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(GloveFx.PINK, at.x, at.y, at.z, 5, 0.25, 0.35, 0.25, 0.0);
				world.spawnParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 3, 0.25, 0.35, 0.25, 0.2);
			}
		}
		spawnFist(rush);
		spawnFist(rush);
		GloveFx.play(world, player, rush.hits % 2 == 0 ? SoundEvents.ENTITY_PLAYER_ATTACK_STRONG
				: SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.7F, 1.2F + world.random.nextFloat() * 0.5F);
	}

	private static void spawnFist(Rush rush) {
		PlayerEntity player = rush.player;
		Vec3d look = player.getRotationVector();
		Vec3d side = look.crossProduct(new Vec3d(0.0, 1.0, 0.0));
		side = side.lengthSquared() < 1.0E-4 ? new Vec3d(1.0, 0.0, 0.0) : side.normalize();
		Vec3d up = side.crossProduct(look);
		double across = (rush.world.random.nextDouble() - 0.5) * 2.0;
		double height = (rush.world.random.nextDouble() - 0.6) * 1.1;
		Vec3d start = player.getEyePos().add(look.multiply(1.1)).add(side.multiply(across)).add(up.multiply(height));
		ItemStack model = new ItemStack(Items.IRON_INGOT);
		model.set(DataComponentTypes.ITEM_MODEL, FryingPanMod.id("glove_fist"));
		Fist fist = new Fist();
		fist.velocity = look.multiply(0.55).subtract(side.multiply(across * 0.08));
		fist.entity = GiantPins.spawnProp(rush.world, start, player.getYaw(), model, 0.8F);
		rush.fists.add(fist);
	}

	private static void moveFists(Rush rush) {
		rush.fists.removeIf(fist -> {
			if (++fist.age >= 5 || fist.entity.isRemoved()) {
				GiantPins.remove(fist.entity);
				return true;
			}
			Vec3d to = fist.entity.getPos().add(fist.velocity);
			fist.entity.setPosition(to.x, to.y, to.z);
			return false;
		});
	}

	/** 난타 마지막의 거대한 고무 파열 */
	private static void finish(Rush rush) {
		PlayerEntity player = rush.player;
		ServerWorld world = rush.world;
		float damage = GloveConfig.FINISH_DAMAGE + GloveConfig.BURST_FINISH_DAMAGE
				* KitchenEnchants.level(rush.gloves, KitchenEnchants.COMBO_BURST);
		HitFeel.shake(player, 2.0F);
		for (LivingEntity target : targets(rush, GloveConfig.RUSH_RANGE + 1.0, GloveConfig.RUSH_ANGLE + 15.0)) {
			DamageSource source = GloveFx.burst(world, player);
			target.timeUntilRegen = 0;
			if (target.damage(world, source, damage)) {
				player.heal(GloveConfig.TASTY_HEAL * KitchenEnchants.level(rush.gloves, KitchenEnchants.TASTY_HIT));
				EnchantmentHelper.onTargetDamaged(world, target, source, rush.gloves);
				Strikes.knockback(world, player, rush.gloves, target, GloveConfig.FINISH_KNOCKBACK,
						target.getX() - player.getX(), target.getZ() - player.getZ());
				target.addVelocity(0.0, 0.35, 0.0);
				target.velocityModified = true;
			}
		}
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d front = player.getPos().add(forward.multiply(2.2)).add(0.0, 1.1, 0.0);
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, front.x, front.y, front.z, 1, 0.0, 0.0, 0.0, 0.0);
		world.spawnParticles(GloveFx.PINK, front.x, front.y, front.z, 55, 1.2, 0.9, 1.2, 0.0);
		for (double radius = 1.0; radius <= 3.0; radius += 1.0) {
			GloveFx.ring(world, front, radius, (int) (radius * 14));
		}
		GloveFx.play(world, player, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.0F, 1.4F);
		GloveFx.play(world, player, SoundEvents.ENTITY_SLIME_SQUISH, 1.6F, 0.5F);
	}

	private static List<LivingEntity> targets(Rush rush, double range, double angle) {
		PlayerEntity player = rush.player;
		Box area = player.getBoundingBox().expand(range + 1.0);
		return Targets.find(rush.world, player, area, true).stream()
				.filter(target -> inCone(player, target, range, angle))
				.filter(target -> !(target instanceof PlayerEntity other) || player.shouldDamagePlayer(other))
				.toList();
	}

	/** 바라보는 방향의 부채꼴 안에 있는지 (angle 은 절반 각도) */
	static boolean inCone(PlayerEntity player, LivingEntity target, double range, double angle) {
		double dx = target.getX() - player.getX();
		double dz = target.getZ() - player.getZ();
		double distance = Math.sqrt(dx * dx + dz * dz);
		double reach = target.getWidth() / 2.0;
		if (distance > range + reach || Math.abs(target.getY() - player.getY()) > 2.5) {
			return false;
		}
		if (distance <= reach + 0.4) {
			return true; // 바로 붙어 있는 대상
		}
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		return (dx * forward.x + dz * forward.z) / distance >= Math.cos(Math.toRadians(angle));
	}

	private static void clear(Rush rush) {
		rush.fists.forEach(fist -> GiantPins.remove(fist.entity));
		rush.fists.clear();
	}
}
