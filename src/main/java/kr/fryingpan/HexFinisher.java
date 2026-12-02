package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** 심연의 주술 해방: 꽂힌 저주를 모두 터뜨리는 전설 피니시. 블록은 바꾸지 않는다. */
public final class HexFinisher {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		LivingEntity target;
		Vec3d center;
		int age;
		int pins;
		int stacks;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private HexFinisher() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(HexFinisher::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !HexSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player)) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.HEX_DOLL);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.hex_skill_wait",
					Text.translatable("skill.fryingpan.hex_finish"), (left + 19) / 20).formatted(Formatting.RED), true);
			return;
		}
		HexSkills.Bond bond = HexSkills.require(world, player);
		if (bond == null) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.HEX_DOLL, HexDollConfig.FINISH_COOLDOWN
				- HexDollConfig.RITUAL_FINISH * KitchenEnchants.level(stack, KitchenEnchants.BLACK_RITUAL));
		HexSkills.cancel(player);
		player.stopUsingItem();
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.target = bond.target;
		cast.center = bond.target.getPos();
		CASTS.put(player.getUuid(), cast);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, HexDollConfig.FINISH_END, 1));
		HexSkills.look(player, stack);
		HexSkills.send(player, HexAnim.FINISH);
		player.sendMessage(Text.translatable("message.fryingpan.hex_finish").formatted(Formatting.DARK_PURPLE,
				Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, 1.5F, 0.7F);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BREWING_STAND_BREW, 2.0F, 0.5F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			boolean held = !owner.isRemoved() && owner.getWorld() == cast.world && HexSkills.usable(owner)
					&& owner.getMainHandStack() == cast.stack;
			// 첫 파동 전에 바꿔 들거나 기절하면 의식이 깨진다. 이미 터지기 시작하면 끝까지 간다.
			boolean broken = cast.age < HexDollConfig.FINISH_WINDUP && !held;
			boolean gone = owner.isRemoved() || !owner.isAlive() || owner.getWorld() != cast.world;
			if (broken || gone || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				if (broken) {
					HexSkills.send(owner, HexAnim.CANCEL);
				}
				HexSkills.look(owner, cast.stack);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		LivingEntity target = cast.target;
		if (target.isAlive() && !target.isRemoved() && target.getWorld() == world) {
			cast.center = target.getPos();
		}
		Vec3d center = cast.center;
		circle(world, center, age);
		if (age < HexDollConfig.FINISH_WINDUP) {
			return true;
		}
		if (age == HexDollConfig.FINISH_WINDUP) {
			consume(cast);
		}
		int step = age - HexDollConfig.FINISH_WINDUP;
		if (step % HexDollConfig.FINISH_PULSE_INTERVAL == 0
				&& step / HexDollConfig.FINISH_PULSE_INTERVAL < HexDollConfig.FINISH_PULSES) {
			pulse(cast);
		} else if (age == HexDollConfig.FINISH_BLAST) {
			blast(cast);
		}
		return age < HexDollConfig.FINISH_END;
	}

	/** 꽂힌 압정과 저주를 모두 의식에 바친다. */
	private static void consume(Cast cast) {
		HexSkills.Bond bond = HexSkills.bond(cast.owner);
		if (bond == null || bond.target != cast.target) {
			return;
		}
		cast.pins = bond.pins(cast.world.getServer().getTicks());
		cast.stacks = bond.stacks;
		bond.stacks = 0;
		bond.clearPins();
		HexCurse.clearPins(cast.target);
	}

	/** 대상 발밑의 가마솥 심연: 끓어오르는 검은 원 */
	private static void circle(ServerWorld world, Vec3d center, int age) {
		double grow = Math.min(1.0, (double) age / HexDollConfig.FINISH_WINDUP);
		double radius = HexDollConfig.FINISH_RADIUS * grow;
		if (age % 2 == 0) {
			for (int i = 0; i < 32; i++) {
				double angle = i * Math.PI / 16.0 + age * 0.08;
				world.spawnParticles(HexCurse.PURPLE, center.x + Math.cos(angle) * radius, center.y + 0.15,
						center.z + Math.sin(angle) * radius, 1, 0.0, 0.0, 0.0, 0.0);
				if (i % 2 == 0) {
					double inner = radius * 0.55;
					world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x + Math.cos(-angle) * inner,
							center.y + 0.12, center.z + Math.sin(-angle) * inner, 1, 0.0, 0.0, 0.0, 0.0);
				}
			}
		}
		world.spawnParticles(HexCurse.VOID, center.x, center.y + 0.2, center.z, 12, radius * 0.4, 0.1, radius * 0.4,
				0.0);
		world.spawnParticles(ParticleTypes.WITCH, center.x, center.y + 0.4, center.z, 4, radius * 0.4, 0.3,
				radius * 0.4, 0.05);
	}

	private static List<LivingEntity> around(Cast cast) {
		double radius = HexDollConfig.FINISH_RADIUS;
		Box box = new Box(cast.center, cast.center).expand(radius + 1.0, 5.0, radius + 1.0);
		return Targets.find(cast.world, cast.owner, box, false).stream()
				.filter(target -> (target == cast.target || HexSkills.foe(cast.owner, target))
						&& ShearSkills.mayHit(cast.owner, target)
						&& Math.hypot(target.getX() - cast.center.x, target.getZ() - cast.center.z)
								<= radius + target.getWidth() / 2.0)
				.toList();
	}

	private static void pulse(Cast cast) {
		ServerWorld world = cast.world;
		float amount = HexDollConfig.PULSE_DAMAGE + HexDollConfig.PULSE_PER_PIN * cast.pins
				+ HexDollConfig.PULSE_PER_STACK * cast.stacks + HexSkills.grudge(cast.stack);
		for (LivingEntity target : around(cast)) {
			HexSkills.curse(world, cast.owner, cast.stack, target,
					target == cast.target ? amount : amount * HexDollConfig.PULSE_SPLASH);
			HexSkills.chain(world, cast.center.add(0.0, 0.2, 0.0), target.getBoundingBox().getCenter(),
					HexCurse.VOID);
			pull(cast, target);
		}
		Vec3d at = cast.center.add(0.0, 1.0, 0.0);
		world.spawnParticles(ParticleTypes.SCULK_SOUL, at.x, at.y, at.z, 14, 0.8, 0.8, 0.8, 0.08);
		world.spawnParticles(HexCurse.BLOOD, at.x, at.y, at.z, 24, 0.7, 0.9, 0.7, 0.0);
		ShearSkills.play(world, at, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 2.0F, 0.6F);
		ShearSkills.play(world, at, SoundEvents.ENTITY_VEX_CHARGE, 1.2F, 0.5F);
		HitFeel.shake(cast.owner, 0.7F);
	}

	/** 파동마다 둘레의 적을 의식의 중심으로 빨아들인다. */
	private static void pull(Cast cast, LivingEntity target) {
		if (!target.isAlive() || MeatHookSkills.boss(target)) {
			return;
		}
		double x = cast.center.x - target.getX();
		double z = cast.center.z - target.getZ();
		double distance = Math.hypot(x, z);
		if (distance <= 1.2) {
			return;
		}
		double speed = Math.min(HexDollConfig.FINISH_PULL, (distance - 1.0) * 0.2);
		target.setVelocity(x / distance * speed, Math.max(target.getVelocity().y, 0.2), z / distance * speed);
		target.velocityModified = true;
	}

	private static void blast(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		float amount = HexDollConfig.BLAST_DAMAGE + HexDollConfig.BLAST_PER_PIN * cast.pins
				+ HexDollConfig.BLAST_PER_STACK * cast.stacks + HexSkills.grudge(cast.stack);
		for (LivingEntity target : around(cast)) {
			boolean main = target == cast.target;
			HexSkills.curse(world, owner, cast.stack, target, main ? amount : amount * HexDollConfig.PULSE_SPLASH);
			if (!target.isAlive()) {
				continue;
			}
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, HexDollConfig.BLAST_WITHER, 1),
					owner);
			target.addStatusEffect(
					new StatusEffectInstance(StatusEffects.WEAKNESS, HexDollConfig.BLAST_WEAKNESS, 0), owner);
			if (!MeatHookSkills.boss(target)) {
				Vec3d velocity = target.getVelocity();
				target.setVelocity(velocity.x, Math.max(velocity.y, HexDollConfig.BLAST_LIFT), velocity.z);
				target.velocityModified = true;
				Stuns.stunOnLanding(world, target, 4, HexDollConfig.BLAST_STUN);
			}
		}
		HexSkills.ring(world, cast.center.add(0.0, 0.3, 0.0), HexDollConfig.FINISH_RADIUS,
				ParticleTypes.SOUL_FIRE_FLAME, 64);
		HexSkills.ring(world, cast.center.add(0.0, 0.3, 0.0), HexDollConfig.FINISH_RADIUS * 0.6,
				ParticleTypes.EXPLOSION, 12);
		Vec3d at = cast.center.add(0.0, 1.0, 0.0);
		for (double height = 0.0; height < 5.0; height += 0.5) {
			world.spawnParticles(HexCurse.VOID, at.x, cast.center.y + height, at.z, 18, 0.5, 0.2, 0.5, 0.0);
		}
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		LegendFx.shockwave(world, cast.center, HexDollConfig.FINISH_RADIUS, 9, 0.3, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.WITCH);
		LegendFx.pillar(world, cast.center, 16.0, 1.3, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SCULK_SOUL);
		LegendFx.spiral(world, cast.center, HexDollConfig.FINISH_RADIUS * 0.4, 9.0, 3.0, ParticleTypes.WITCH);
		LegendFx.burst(world, at, 90, 0.8, ParticleTypes.SOUL_FIRE_FLAME);
		LegendFx.slam(world, cast.center, 1.5F);
		world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 120, 0.4, 0.5, 0.4, 0.3);
		world.spawnParticles(ParticleTypes.SCULK_SOUL, at.x, at.y, at.z, 40, 2.0, 1.0, 2.0, 0.1);
		world.spawnParticles(ParticleTypes.WITCH, at.x, at.y, at.z, 90, 2.5, 1.0, 2.5, 0.3);
		ShearSkills.play(world, at, SoundEvents.ENTITY_WARDEN_SONIC_BOOM, 1.6F, 0.7F);
		ShearSkills.play(world, at, SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, 1.0F, 0.6F);
		ShearSkills.play(world, at, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.0F, 0.6F);
		HitFeel.shake(owner, 2.0F);
	}
}
