package kr.fryingpan;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * 내부 과열 중첩. 중첩당 느려지고, 5중첩이 되면 방어구를 무시하는 스파크 폭발이 터져 주변으로 옮겨 붙는다.
 * 폭발은 피해를 주던 중이 아니라 틱이 끝날 때 처리한다.
 */
public final class Overheat {
	static final RegistryKey<DamageType> OVERHEAT =
			RegistryKey.of(RegistryKeys.DAMAGE_TYPE, FryingPanMod.id("overheat"));
	private static final Identifier SLOW = FryingPanMod.id("overheat_slow");
	private static final ParticleEffect HOT = new DustParticleEffect(0xFF5A12, 1.1F);

	private static final class Heat {
		LivingEntity target;
		int stacks;
		int expires;
		int lockedUntil;
	}

	private static final class Burst {
		LivingEntity target;
		PlayerEntity owner;
		ItemStack stack;
		int at;
		boolean spread;
	}

	private static final Map<UUID, Heat> HEATS = new HashMap<>();
	private static final List<Burst> BURSTS = new ArrayList<>();

	private Overheat() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Overheat::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			HEATS.values().forEach(heat -> slow(heat.target, 0));
			HEATS.clear();
			BURSTS.clear();
		});
	}

	public static int stacks(LivingEntity target) {
		Heat heat = HEATS.get(target.getUuid());
		return heat != null && heat.target == target ? heat.stacks : 0;
	}

	private static Heat heat(LivingEntity target) {
		Heat heat = HEATS.get(target.getUuid());
		if (heat == null || heat.target != target) {
			heat = new Heat();
			heat.target = target;
			HEATS.put(target.getUuid(), heat);
		}
		return heat;
	}

	/** 중첩을 더한다. 가득 차면 이번 틱이 끝날 때 터진다. */
	static void add(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target, int amount) {
		if (!target.isAlive()) {
			return;
		}
		int now = world.getServer().getTicks();
		Heat heat = heat(target);
		if (now < heat.lockedUntil) {
			return;
		}
		heat.stacks += amount;
		heat.expires = now + MicrowaveConfig.STACK_TICKS;
		if (heat.stacks >= MicrowaveConfig.MAX_STACKS) {
			burst(world, owner, stack, target, 0, true);
		} else {
			slow(target, heat.stacks);
		}
	}

	/** delay 틱 뒤에 과열 폭발. spread 가 아니면 주변으로 옮겨 붙지 않는다. */
	static void burst(ServerWorld world, PlayerEntity owner, ItemStack stack, LivingEntity target, int delay,
			boolean spread) {
		int now = world.getServer().getTicks();
		Heat heat = heat(target);
		heat.stacks = 0;
		heat.lockedUntil = now + delay + MicrowaveConfig.OVERHEAT_LOCK;
		heat.expires = heat.lockedUntil;
		slow(target, 0);
		Burst burst = new Burst();
		burst.target = target;
		burst.owner = owner;
		burst.stack = stack;
		burst.at = now + delay;
		burst.spread = spread;
		BURSTS.add(burst);
	}

	private static void explode(ServerWorld world, Burst burst) {
		PlayerEntity owner = burst.owner;
		LivingEntity target = burst.target;
		Vec3d at = target.getBoundingBox().getCenter();
		int conduction = KitchenEnchants.level(burst.stack, KitchenEnchants.HEAT_CONDUCTION);
		float extra = MicrowaveConfig.CONDUCTION_DAMAGE * conduction;
		world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 36, 0.35, 0.5, 0.35, 0.5);
		world.spawnParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 18, 0.25, 0.35, 0.25, 0.08);
		world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		MicrowaveSkills.play(world, at, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 1.1F, 1.3F);
		MicrowaveSkills.play(world, at, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, 0.5F, 1.9F);
		if (MicrowaveSkills.damage(world, owner, target, OVERHEAT, MicrowaveConfig.OVERHEAT_DAMAGE + extra)) {
			if (target.isAlive()) {
				target.setOnFireFor(MicrowaveConfig.OVERHEAT_BURN_SECONDS);
				target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 15, 1));
			}
		}
		if (!burst.spread) {
			return;
		}
		double radius = MicrowaveConfig.SPARK_RADIUS + MicrowaveConfig.CONDUCTION_RADIUS * conduction;
		for (LivingEntity other : Targets.find(world, owner, new Box(at, at).expand(radius + 1.5), false)) {
			Vec3d to = other.getBoundingBox().getCenter();
			if (other == target || to.distanceTo(at) > radius + other.getWidth() / 2.0
					|| !MicrowaveSkills.mayHit(owner, other)) {
				continue;
			}
			for (double d = 0.2; d < 1.0; d += 0.2) {
				Vec3d point = at.lerp(to, d);
				world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, point.x, point.y, point.z, 3, 0.08, 0.08, 0.08, 0.0);
			}
			if (MicrowaveSkills.damage(world, owner, other, OVERHEAT, MicrowaveConfig.SPARK_DAMAGE + extra * 0.5F)) {
				add(world, owner, burst.stack, other, MicrowaveConfig.SPARK_STACKS);
			}
		}
	}

	private static boolean boss(LivingEntity target) {
		EntityType<?> type = target.getType();
		return type == EntityType.WITHER || type == EntityType.ENDER_DRAGON || type == EntityType.WARDEN
				|| type == EntityType.ELDER_GUARDIAN || type == KitchenBoss.MAD_CHEF
				|| type == FoodMonsters.type(FoodMonsters.Kind.PUMPKIN);
	}

	/** 중첩만큼 느리게. 보스는 느려지지 않는다. */
	private static void slow(LivingEntity target, int stacks) {
		EntityAttributeInstance speed = target.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
		if (speed == null) {
			return;
		}
		speed.removeModifier(SLOW);
		if (stacks > 0 && !boss(target)) {
			speed.addTemporaryModifier(new EntityAttributeModifier(SLOW, -MicrowaveConfig.SLOW_PER_STACK * stacks,
					EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void tick(MinecraftServer server) {
		int now = server.getTicks();
		// 터지면서 새 폭발이 예약될 수 있으므로, 지금 때가 된 것만 먼저 꺼낸다.
		List<Burst> due = new ArrayList<>();
		BURSTS.removeIf(burst -> {
			if (now < burst.at) {
				return false;
			}
			due.add(burst);
			return true;
		});
		for (Burst burst : due) {
			if (burst.target.isAlive() && !burst.target.isRemoved()
					&& burst.target.getWorld() instanceof ServerWorld world) {
				explode(world, burst);
			}
		}
		HEATS.values().removeIf(heat -> {
			LivingEntity target = heat.target;
			if (target.isRemoved() || !target.isAlive() || now >= heat.expires) {
				slow(target, 0);
				return true;
			}
			if (heat.stacks > 0 && now % 5 == 0 && target.getWorld() instanceof ServerWorld world) {
				world.spawnParticles(HOT, target.getX(), target.getY() + target.getHeight() + 0.2, target.getZ(),
						heat.stacks, 0.25, 0.04, 0.25, 0.0);
			}
			return false;
		});
	}
}
