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
 * F: 종말의 시각. 모래시계를 높이 들어 시간 왜곡장을 펼치면 둘레의 적이 모두 멈춘다.
 * 멈춘 시간 속에서 모래가 두 번 쏟아져 균열이 깊어지고, 마지막에 쌓인 균열과 기록된 피해가 한꺼번에 무너진다.
 */
public final class HourglassFinale {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d center;
		int age;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private HourglassFinale() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(HourglassFinale::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !HourglassSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.HOURGLASS_RUIN);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.hourglass_epoch_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.HOURGLASS_RUIN, HourglassConfig.EPOCH_COOLDOWN
				- HourglassConfig.EPOCH_CUT * KitchenEnchants.level(stack, KitchenEnchants.EPOCH_LORD));
		HourglassSkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.center = player.getPos();
		CASTS.put(player.getUuid(), cast);
		HourglassSkills.busy(player, HourglassConfig.EPOCH_CHARGE + HourglassConfig.EPOCH_COLLAPSE + 6);
		HourglassSkills.send(player, HourglassAnim.EPOCH);
		HourglassSkills.markDirty(player);
		HourglassSkills.refresh(player);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,
				HourglassConfig.EPOCH_CHARGE + HourglassConfig.EPOCH_COLLAPSE, 1, false, true, true));
		player.sendMessage(Text.translatable("message.fryingpan.hourglass_epoch").formatted(Formatting.GOLD, Formatting.BOLD), true);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.5F, 0.5F);
		ShearSkills.play(world, cast.center, SoundEvents.ENTITY_WITHER_SPAWN, 0.5F, 0.6F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 멈춘다. (재사용 대기는 그대로, 이미 멈춘 적은 시간이 지나면 풀린다)
			if (owner.isRemoved() || owner.getWorld() != cast.world || !HourglassSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				HourglassSkills.markDirty(owner);
				HourglassSkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		Vec3d c = cast.center;
		if (age < HourglassConfig.EPOCH_CHARGE) { // 모래가 바깥에서 안으로 빨려 든다.
			double r = HourglassConfig.EPOCH_RADIUS * (1.0 - age / (double) HourglassConfig.EPOCH_CHARGE) + 1.0;
			for (int i = 0; i < 20; i++) {
				double a = Math.PI * 2.0 * i / 20.0 + age * 0.2;
				world.spawnParticles(i % 3 == 0 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.WAX_ON, c.x + Math.cos(a) * r,
						c.y + 0.4 + (i % 4) * 0.6, c.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
			}
			if (age % 4 == 0) {
				ShearSkills.play(world, c, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.0F, 0.5F + age * 0.03F);
			}
			return true;
		}
		int step = age - HourglassConfig.EPOCH_CHARGE;
		if (step == 0) {
			freeze(cast);
		}
		for (int pulse : HourglassConfig.EPOCH_PULSES) {
			if (step == pulse) {
				rain(cast);
			}
		}
		if (step % 3 == 0) { // 멈춘 시간의 고리
			for (int i = 0; i < 24; i++) {
				double a = Math.PI * 2.0 * i / 24.0 + step * 0.05;
				world.spawnParticles(ParticleTypes.WAX_ON, c.x + Math.cos(a) * HourglassConfig.EPOCH_RADIUS, c.y + 0.2 + (step % 9) * 0.25,
						c.z + Math.sin(a) * HourglassConfig.EPOCH_RADIUS, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		if (step == HourglassConfig.EPOCH_COLLAPSE) {
			collapse(cast);
		}
		return step < HourglassConfig.EPOCH_COLLAPSE;
	}

	private static void freeze(Cast cast) {
		ServerWorld world = cast.world;
		for (LivingEntity target : PurgatorySkills.around(world, cast.owner, cast.center, HourglassConfig.EPOCH_RADIUS)) {
			Stuns.stun(world, target, HourglassConfig.EPOCH_FREEZE);
			target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, HourglassConfig.EPOCH_FREEZE, 6, false, true, true));
			HourglassSkills.addCrack(world, cast.stack, target, 2);
			world.spawnParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getBodyY(0.5), target.getZ(), 14, 0.4, 0.6, 0.4, 0.2);
		}
		LegendFx.shockwave(world, cast.center, HourglassConfig.EPOCH_RADIUS, 8, 0.3, ParticleTypes.END_ROD, ParticleTypes.REVERSE_PORTAL);
		LegendFx.pillar(world, cast.center, 14.0, 1.0, ParticleTypes.REVERSE_PORTAL, ParticleTypes.END_ROD);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BEACON_DEACTIVATE, 1.6F, 0.4F);
		ShearSkills.play(world, cast.center, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 0.5F, 1.6F);
		HitFeel.shake(cast.owner, 1.0F);
	}

	private static void rain(Cast cast) {
		ServerWorld world = cast.world;
		float bonus = HourglassConfig.EPOCH_PULSE + HourglassConfig.EPOCH_BONUS
				* KitchenEnchants.level(cast.stack, KitchenEnchants.EPOCH_LORD) / 3.0F;
		for (LivingEntity target : PurgatorySkills.around(world, cast.owner, cast.center, HourglassConfig.EPOCH_RADIUS)) {
			if (HourglassSkills.strike(world, cast.owner, cast.stack, target, bonus * 0.4F, bonus * 0.6F, false) && target.isAlive()) {
				HourglassSkills.addCrack(world, cast.stack, target, 2);
			}
			for (int i = 0; i < 5; i++) { // 머리 위에서 쏟아지는 검은 모래
				world.spawnParticles(ParticleTypes.SCULK_SOUL, target.getX(), target.getY() + 2.5 - i * 0.5, target.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
			}
		}
		LegendFx.shockwave(world, cast.center, HourglassConfig.EPOCH_RADIUS * 0.8, 4, 0.5, ParticleTypes.WAX_ON, ParticleTypes.SCULK_SOUL);
		LegendFx.spiral(world, cast.center, HourglassConfig.EPOCH_RADIUS * 0.5, 9.0, 3.0, ParticleTypes.WAX_ON);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_SAND_BREAK, 1.4F, 0.4F);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 1.2F, 0.5F);
		HitFeel.shake(cast.owner, 0.8F);
	}

	private static void collapse(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		int level = KitchenEnchants.level(cast.stack, KitchenEnchants.EPOCH_LORD);
		Vec3d c = cast.center;
		for (LivingEntity target : PurgatorySkills.around(world, owner, c, HourglassConfig.EPOCH_RADIUS)) {
			float damage = HourglassConfig.EPOCH_FINAL + HourglassConfig.EPOCH_BONUS * level
					+ HourglassConfig.EPOCH_PER_CRACK * HourglassSkills.cracks(target)
					+ HourglassConfig.EPOCH_RECORD * HourglassSkills.recorded(target);
			Stuns.free(target);
			HourglassSkills.clearCracks(target);
			if (HourglassSkills.strike(world, owner, cast.stack, target, damage * 0.4F, damage * 0.6F, false) && target.isAlive()) {
				Vec3d v = target.getVelocity();
				target.setVelocity(v.x, Math.max(v.y, 0.55), v.z);
				target.velocityModified = true;
				Vec3d away = target.getPos().subtract(c);
				Strikes.knockback(world, owner, cast.stack, target, 0.8, away.x, away.z);
			}
		}
		for (int i = 0; i < 6; i++) { // 무너지는 모래시계: 중심에서 퍼지는 고리
			double r = 1.5 + i * 1.5;
			for (int k = 0; k < 24; k++) {
				double a = Math.PI * 2.0 * k / 24.0;
				world.spawnParticles(i % 2 == 0 ? ParticleTypes.WAX_ON : ParticleTypes.REVERSE_PORTAL, c.x + Math.cos(a) * r, c.y + 0.5,
						c.z + Math.sin(a) * r, 1, 0.05, 0.05, 0.05, 0.0);
			}
		}
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 0.6, c.z, 1, 0.0, 0.0, 0.0, 0.0);
		LegendFx.shockwave(world, c, HourglassConfig.EPOCH_RADIUS + 3.0, 9, 0.3, ParticleTypes.END_ROD, ParticleTypes.WAX_ON);
		LegendFx.pillar(world, c, 18.0, 1.4, ParticleTypes.SCULK_SOUL, ParticleTypes.END_ROD);
		LegendFx.burst(world, c.add(0.0, 1.0, 0.0), 90, 0.8, ParticleTypes.WAX_ON);
		LegendFx.burst(world, c.add(0.0, 1.0, 0.0), 50, 0.6, ParticleTypes.REVERSE_PORTAL);
		LegendFx.slam(world, c, 1.5F);
		ShearSkills.play(world, c, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.8F, 0.5F);
		ShearSkills.play(world, c, SoundEvents.ENTITY_WITHER_BREAK_BLOCK, 1.0F, 0.5F);
		ShearSkills.play(world, c, SoundEvents.BLOCK_ANVIL_LAND, 1.4F, 0.4F);
		HitFeel.shake(owner, 2.2F);
	}
}
