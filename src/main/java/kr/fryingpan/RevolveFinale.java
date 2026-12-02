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
import net.minecraft.util.math.Vec3d;

/**
 * F: 종막의 카빙 — 천 개의 밤과 새벽. 주변이 어둠에 잠기고 수십 자루의 쌍검 환영이 연달아 베어낸 뒤,
 * 거대한 밤과 새벽의 칼날이 X 로 교차해 내리꽂힌다. 체력이 낮은 적은 방어구를 무시하는 처형 피해를 입는다.
 */
public final class RevolveFinale {
	private static final int LINGER = 10;

	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d center;
		Vec3d dir;
		int age;
		Phantoms.Ghost[] ghosts;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private RevolveFinale() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(RevolveFinale::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !RevolveSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.REVOLVING_SCYTHE);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.revolve_finale_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.REVOLVING_SCYTHE, RevolveConfig.FINALE_COOLDOWN
				- RevolveConfig.FEAST_CUT * KitchenEnchants.level(stack, KitchenEnchants.BLOOD_MOON));
		RevolveSkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.center = player.getPos();
		cast.dir = HarvestPhantoms.forward(player);
		CASTS.put(player.getUuid(), cast);
		cast.ghosts = RevolvePhantoms.finale(world, player, cast.center, cast.dir, RevolveConfig.FINALE_CHARGE,
				RevolveConfig.FINALE_FALL, LINGER);
		RevolveSkills.busy(player, RevolveConfig.FINALE_CHARGE + RevolveConfig.FINALE_FALL + LINGER);
		RevolveSkills.send(player, RevolveAnim.FINALE);
		RevolveSkills.markDirty(player);
		RevolveSkills.refresh(player);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,
				RevolveConfig.FINALE_CHARGE + RevolveConfig.FINALE_FALL, 1, false, true, true));
		player.sendMessage(Text.translatable("message.fryingpan.revolve_finale").formatted(Formatting.DARK_PURPLE, Formatting.BOLD), true);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.4F, 0.6F);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BELL_USE, 1.2F, 0.5F);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 1.2F, 0.6F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			if (owner.isRemoved() || owner.getWorld() != cast.world || !RevolveSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				if (cast.ghosts != null) {
					for (Phantoms.Ghost ghost : cast.ghosts) {
						ghost.kill();
					}
				}
				RevolveSkills.markDirty(owner);
				RevolveSkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		Vec3d c = cast.center;
		int impact = RevolveConfig.FINALE_CHARGE + RevolveConfig.FINALE_FALL;
		if (age < RevolveConfig.FINALE_CHARGE) { // 빛이 꺼지듯 어둠이 내리고 칼날이 모여든다.
			double r = 8.0 * (1.0 - age / (double) RevolveConfig.FINALE_CHARGE) + 1.0;
			world.spawnParticles(ParticleTypes.SQUID_INK, c.x, c.y + 1.0, c.z, 6, r * 0.5, 0.9, r * 0.5, 0.03);
			world.spawnParticles(CleaverFx.RED, c.x, c.y + 1.4, c.z, 2, r * 0.4, 0.9, r * 0.4, 0.03);
			if (age % 5 == 0) {
				ShearSkills.play(world, c, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.1F, 0.6F + age * 0.01F);
			}
		}
		if (age >= RevolveConfig.FLURRY_FROM && age < impact && (age - RevolveConfig.FLURRY_FROM) % RevolveConfig.FLURRY_EVERY == 0) {
			flurry(cast, age);
		}
		if (age == RevolveConfig.FINALE_CHARGE) {
			ShearSkills.play(world, c, SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 1.4F, 0.6F);
		}
		if (age == impact) {
			execute(cast);
		}
		return age < impact + LINGER;
	}

	/** 천 개의 칼날: 쌍검 환영이 둘레를 쉴 새 없이 벤다. */
	private static void flurry(Cast cast, int age) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		RevolvePhantoms.flurry(world, cast.center, RevolveConfig.FLURRY_RADIUS, age);
		for (LivingEntity target : PurgatorySkills.around(world, owner, cast.center, RevolveConfig.FLURRY_RADIUS)) {
			target.timeUntilRegen = 0;
			Vec3d in = cast.center.subtract(target.getPos());
			double dist = Math.max(0.5, Math.sqrt(in.x * in.x + in.z * in.z));
			if (dist > 1.6) { // 거대한 회전이 적을 중심으로 끌어당긴다.
				target.addVelocity(in.x / dist * RevolveConfig.FLURRY_PULL, 0.0, in.z / dist * RevolveConfig.FLURRY_PULL);
				target.velocityModified = true;
			}
			if (RevolveSkills.strike(world, owner, cast.stack, target, 0.0F, RevolveConfig.FLURRY_PIERCE, 0) && target.isAlive()) {
				RevolveSkills.bleed(world, owner, cast.stack, target);
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 3, 0.3, 0.4, 0.3, 0.0);
				world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 2, 0.3, 0.4, 0.3, 0.1);
			}
		}
		ShearSkills.play(world, cast.center, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7F, 0.8F + (age % 6) * 0.12F);
	}

	private static void execute(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		int level = KitchenEnchants.level(stack, KitchenEnchants.BLOOD_MOON);
		int stacks = RevolveSkills.stacks(owner);
		float healed = 0.0F;
		for (LivingEntity target : PurgatorySkills.around(world, owner, cast.center, RevolveConfig.FINALE_WIDTH)) {
			int bleeding = RevolveSkills.takeBleed(target);
			float damage = RevolveConfig.FINALE_DAMAGE + RevolveConfig.FEAST_BONUS * level
					+ RevolveConfig.FINALE_PER_STACK * stacks + RevolveConfig.FINALE_PER_BLEED * bleeding;
			Stuns.free(target);
			float before = target.getHealth();
			// 월식: 방어구를 무시하는 광역 폭발
			if (!RevolveSkills.strike(world, owner, stack, target, 0.0F, damage, 0)) {
				continue;
			}
			healed += Math.max(0.0F, before - (target.isAlive() ? target.getHealth() : 0.0F)) * RevolveConfig.FINALE_HEAL;
			if (!target.isAlive()) {
				continue;
			}
			Vec3d v = target.getVelocity();
			target.setVelocity(v.x, Math.max(v.y, 0.45), v.z);
			target.velocityModified = true;
			Stuns.stunOnLanding(world, target, 1, 30);
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 10 + bleeding * 2, 0.4, 0.5, 0.4, 0.0);
			world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 10, 0.4, 0.5, 0.4, 0.15);
		}
		if (healed > 0.0F) {
			owner.heal(Math.min(RevolveConfig.FINALE_HEAL_CAP, healed));
		}
		RevolveSkills.spendStacks(owner, stacks);
		RevolvePhantoms.finaleImpact(world, cast.center, cast.dir, RevolveConfig.FINALE_LENGTH);
		for (double d = 1.5; d <= RevolveConfig.FINALE_LENGTH; d += 1.7) { // 교차한 칼날이 훑은 자리를 따라 빛기둥이 솟는다.
			Vec3d spot = cast.center.add(cast.dir.multiply(d));
			LegendFx.later(world, (int) (d / 1.7), () -> {
				LegendFx.pillar(world, spot, 6.0, 0.5, ParticleTypes.SOUL_FIRE_FLAME, CleaverFx.RED);
				LegendFx.burst(world, spot.add(0.0, 0.5, 0.0), 8, 0.35, CleaverFx.RED);
			});
		}
		Vec3d mid = cast.center.add(cast.dir.multiply(RevolveConfig.FINALE_LENGTH * 0.5));
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, mid.x, mid.y + 0.6, mid.z, 1, 0.0, 0.0, 0.0, 0.0);
		LegendFx.shockwave(world, mid, RevolveConfig.FINALE_WIDTH + 3.0, 8, 0.3, ParticleTypes.SOUL_FIRE_FLAME, CleaverFx.RED);
		LegendFx.burst(world, mid.add(0.0, 1.0, 0.0), 80, 0.8, CleaverFx.RED);
		LegendFx.slam(world, mid, 1.4F);
		ShearSkills.play(world, mid, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.5F, 0.6F);
		ShearSkills.play(world, mid, SoundEvents.ITEM_TRIDENT_THUNDER, 1.0F, 0.7F);
		ShearSkills.play(world, mid, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.6F, 0.3F);
		ShearSkills.play(world, mid, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 1.4F, 0.5F);
		HitFeel.shake(owner, 2.0F);
	}
}
