package kr.fryingpan;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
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
 * F: 연옥의 심판 일도양단. 달궈진 식칼을 머리 위로 치켜들어 불길을 모았다가, 전방으로 흑염과 용암의
 * 참격 파동을 세 번 연달아 내리꽂고 마지막에 방어를 무시하는 일격으로 끝낸다. 쌓인 담금질 온도를 모두 쓴다.
 */
public final class PurgatoryJudgment {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d from;
		Vec3d dir;
		int heat;
		int age;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private PurgatoryJudgment() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(PurgatoryJudgment::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !PurgatorySkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.PURGATORY_CLEAVER);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.purgatory_judgment_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.PURGATORY_CLEAVER, PurgatoryConfig.JUDGE_COOLDOWN
				- PurgatoryConfig.FURNACE_CUT * KitchenEnchants.level(stack, KitchenEnchants.FURNACE_LORD));
		PurgatorySkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.from = player.getPos();
		cast.dir = Vec3d.fromPolar(0.0F, player.getYaw());
		cast.heat = PurgatorySkills.heat(player);
		CASTS.put(player.getUuid(), cast);
		PurgatorySkills.busy(player, PurgatoryConfig.JUDGE_CHARGE + 14);
		PurgatorySkills.send(player, PurgatoryAnim.JUDGMENT);
		PurgatorySkills.markDirty(player);
		player.sendMessage(Text.translatable("message.fryingpan.purgatory_judgment")
				.formatted(Formatting.DARK_RED, Formatting.BOLD), true);
		ShearSkills.play(world, cast.from, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.4F, 0.5F);
		ShearSkills.play(world, cast.from, SoundEvents.ENTITY_WITHER_SPAWN, 0.5F, 1.6F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 내리치기 전에 멈춘다. (재사용 대기는 그대로)
			if (owner.isRemoved() || owner.getWorld() != cast.world || !PurgatorySkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				PurgatorySkills.markDirty(owner);
				PurgatorySkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		if (age < PurgatoryConfig.JUDGE_CHARGE) { // 칼날 끝으로 불길이 빨려 든다.
			Vec3d top = owner.getPos().add(0.0, 2.6, 0.0);
			for (int i = 0; i < 3; i++) {
				double a = world.random.nextDouble() * Math.PI * 2.0;
				double r = 2.5 * (1.0 - age / (double) PurgatoryConfig.JUDGE_CHARGE) + 0.3;
				world.spawnParticles(ParticleTypes.FLAME, top.x + Math.cos(a) * r, top.y - r * 0.3, top.z + Math.sin(a) * r,
						1, 0.0, 0.0, 0.0, 0.0);
				world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, top.x, top.y + 0.2, top.z, 1, 0.1, 0.4, 0.1, 0.01);
			}
			if (age % 4 == 0) {
				ShearSkills.play(world, owner.getPos(), SoundEvents.BLOCK_LAVA_POP, 0.9F, 0.5F + age * 0.03F);
			}
			return true;
		}
		int step = age - PurgatoryConfig.JUDGE_CHARGE;
		if (step == 0 || step == 4 || step == 8) {
			slash(cast, step / 4);
		}
		return step < 8;
	}

	private static void slash(Cast cast, int index) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		boolean last = index == 2;
		int level = KitchenEnchants.level(stack, KitchenEnchants.FURNACE_LORD);
		float base = PurgatoryConfig.JUDGE_SLASH + PurgatoryConfig.FURNACE_BONUS * level / 3.0F;
		if (last) {
			PurgatorySkills.spendAllHeat(owner); // 쌓인 온도를 모두 쓴다. (피해는 시작할 때의 온도로 정해졌다.)
		}
		List<LivingEntity> targets = PurgatorySkills.lane(world, owner, cast.from, cast.dir,
				PurgatoryConfig.JUDGE_LENGTH, PurgatoryConfig.JUDGE_WIDTH);
		for (LivingEntity target : targets) {
			Stuns.free(target);
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, owner, stack, target, base * (1.0F + cast.heat * 0.004F)) || !target.isAlive()) {
				continue;
			}
			PurgatorySkills.addScorch(world, owner, stack, target, 1);
			Vec3d v = target.getVelocity();
			target.setVelocity(v.x, Math.max(v.y, 0.25 + 0.1 * index), v.z);
			target.velocityModified = true;
			if (last) {
				float finish = PurgatoryConfig.JUDGE_FINAL + 0.2F * cast.heat + PurgatoryConfig.FURNACE_BONUS * level;
				PurgatorySkills.flameDamage(world, owner, stack, target, finish);
				if (target.isAlive()) {
					PurgatorySkills.addScorch(world, owner, stack, target, PurgatoryConfig.MAX_SCORCH);
					Vec3d at = target.getBoundingBox().getCenter();
					world.spawnParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				}
			}
		}
		// 참격 파동: 갈수록 두껍고 붉다.
		for (double d = 1.0; d <= PurgatoryConfig.JUDGE_LENGTH; d += 0.7) {
			Vec3d at = cast.from.add(cast.dir.multiply(d));
			for (double side = -PurgatoryConfig.JUDGE_WIDTH; side <= PurgatoryConfig.JUDGE_WIDTH; side += 1.2) {
				double x = at.x + cast.dir.z * side;
				double z = at.z - cast.dir.x * side;
				world.spawnParticles(ParticleTypes.FLAME, x, at.y + 0.4 + index * 0.5, z, 1, 0.1, 0.3, 0.1, 0.08);
				if (d % 2.1 < 0.7) {
					world.spawnParticles(ParticleTypes.LAVA, x, at.y + 0.3, z, 1, 0.1, 0.1, 0.1, 0.0);
				}
			}
			world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.8, at.z, 3, 0.2, 0.7, 0.2, 0.1);
			if (last) {
				world.spawnParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.6, at.z, 2, 0.4, 0.6, 0.4, 0.03);
			}
		}
		ShearSkills.play(world, cast.from.add(cast.dir.multiply(3.0)), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.5F, 0.4F + index * 0.1F);
		ShearSkills.play(world, cast.from.add(cast.dir.multiply(4.0)), SoundEvents.BLOCK_ANVIL_LAND, 1.2F, 0.5F);
		if (last) {
			Vec3d end = cast.from.add(cast.dir.multiply(PurgatoryConfig.JUDGE_LENGTH));
			world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, end.x, end.y + 0.6, end.z, 1, 0.0, 0.0, 0.0, 0.0);
			ShearSkills.play(world, cast.from.add(cast.dir.multiply(6.0)), SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.6F, 0.5F);
			ShearSkills.play(world, cast.from, SoundEvents.ENTITY_WITHER_BREAK_BLOCK, 0.8F, 0.6F);
			HitFeel.shake(owner, 2.0F);
		} else {
			HitFeel.shake(owner, 1.2F);
		}
	}
}
