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
 * F: 심연의 최후 만찬. 허공에 수십 자루의 환영 은식기를 펼쳐 전방으로 폭우처럼 쏟아붓고,
 * 마지막에 거대한 식기들이 교차하며 터진다. 쌓인 포식 스택을 모두 쓰고 은식기를 전부 거둔다.
 */
public final class GluttonyFeast {
	private static final int[] WAVES = {0, 3, 6, 9, 12};
	private static final int FINALE = 17;

	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d from;
		Vec3d dir;
		int stacks;
		int age;
		final List<Phantoms.Ghost> plates = new java.util.ArrayList<>();
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private GluttonyFeast() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(GluttonyFeast::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !GluttonySkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.GLUTTONY_SILVERWARE);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.gluttony_feast_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.GLUTTONY_SILVERWARE, GluttonyConfig.FEAST_COOLDOWN
				- GluttonyConfig.HOST_CUT * KitchenEnchants.level(stack, KitchenEnchants.BANQUET_HOST));
		GluttonySkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.from = player.getPos();
		cast.dir = Vec3d.fromPolar(0.0F, player.getYaw());
		cast.stacks = GluttonySkills.stacks(player);
		CASTS.put(player.getUuid(), cast);
		for (int i = 0; i < 10; i++) { // 머리 위에 환영 식기의 군단이 펼쳐진다.
			int slot = i;
			cast.plates.add(Phantoms.spawn(world, FryingPanMod.GLUTTONY_SILVERWARE, i % 2 == 0 ? Phantoms.A : Phantoms.B, cast.from,
					new org.joml.Quaternionf(), 1.0F, 1 << 20, ghost -> orbit(cast, ghost, slot)));
		}
		GluttonySkills.busy(player, GluttonyConfig.FEAST_CHARGE + FINALE + 6);
		GluttonySkills.send(player, GluttonyAnim.FEAST);
		GluttonySkills.markDirty(player);
		player.sendMessage(Text.translatable("message.fryingpan.gluttony_feast").formatted(Formatting.DARK_PURPLE, Formatting.BOLD), true);
		ShearSkills.play(world, cast.from, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.4F, 0.5F);
		ShearSkills.play(world, cast.from, SoundEvents.ENTITY_WITHER_SPAWN, 0.5F, 1.8F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			if (owner.isRemoved() || owner.getWorld() != cast.world || !GluttonySkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				cast.plates.forEach(Phantoms.Ghost::kill);
				CASTS.remove(owner.getUuid(), cast);
				GluttonySkills.markDirty(owner);
				GluttonySkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		if (age < GluttonyConfig.FEAST_CHARGE) { // 허공에 환영 식기의 군단이 펼쳐진다.
			if (age % 4 == 0) {
				ShearSkills.play(world, owner.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 0.9F, 0.5F + age * 0.04F);
			}
			return true;
		}
		int step = age - GluttonyConfig.FEAST_CHARGE;
		for (int i = 0; i < WAVES.length; i++) {
			if (step == WAVES[i]) {
				wave(cast, i);
			}
		}
		if (step == FINALE) {
			finale(cast);
		}
		return step < FINALE;
	}

	private static void wave(Cast cast, int index) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		float base = GluttonyConfig.FEAST_WAVE + GluttonyConfig.HOST_BONUS * KitchenEnchants.level(stack, KitchenEnchants.BANQUET_HOST) / 3.0F;
		for (LivingEntity target : lane(world, owner, cast)) {
			target.timeUntilRegen = 0;
			if (GluttonySkills.strike(world, owner, stack, target, base * 0.5F, base * 0.5F) && target.isAlive()) {
				GluttonySkills.addBleed(world, owner, stack, target, 1);
			}
		}
		for (double d = 1.0; d <= GluttonyConfig.FEAST_LENGTH; d += 2.0) { // 위에서 비스듬히 쏟아지는 은식기 폭우
			for (double side = -GluttonyConfig.FEAST_WIDTH; side <= GluttonyConfig.FEAST_WIDTH; side += 2.6) {
				double x = cast.from.x + cast.dir.x * d + cast.dir.z * side;
				double z = cast.from.z + cast.dir.z * d - cast.dir.x * side;
				world.spawnParticles(ParticleTypes.END_ROD, x, cast.from.y + 3.0 - (d % 3.0), z, 1, 0.1, 0.5, 0.1, 0.0);
				if ((int) (d + side * 3.0 + index) % 4 == 0) {
					world.spawnParticles(ParticleTypes.CRIT, x, cast.from.y + 0.6, z, 2, 0.1, 0.2, 0.1, 0.2);
				}
			}
		}
		for (int k = 0; k < 2; k++) { // 대기하던 접시가 앞으로 쏟아진다.
			int at = index * 2 + k;
			if (at < cast.plates.size()) {
				double side = (k == 0 ? -1.0 : 1.0) * (1.0 + index * 0.5);
				Vec3d to = cast.from.add(cast.dir.multiply(5.0 + index * 2.5)).add(cast.dir.z * side, 0.6, -cast.dir.x * side);
				GluttonySkills.launch(cast.plates.get(at), to, 5);
			}
		}
		ShearSkills.play(world, cast.from.add(cast.dir.multiply(4.0)), SoundEvents.BLOCK_CHAIN_BREAK, 1.2F, 0.7F + index * 0.1F);
		ShearSkills.play(world, cast.from.add(cast.dir.multiply(6.0)), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 1.6F);
		HitFeel.shake(owner, 0.8F);
	}

	private static void orbit(Cast cast, Phantoms.Ghost ghost, int slot) {
		double charge = Math.min(1.0, ghost.age / (double) GluttonyConfig.FEAST_CHARGE);
		double a = ghost.age * (0.12 + 0.18 * charge) + Math.PI * 2.0 * slot / 10.0;
		double r = 1.4 + 2.4 * charge;
		Vec3d base = cast.owner.getPos();
		ghost.pos = base.add(Math.cos(a) * r, 2.4 + 0.5 * Math.sin(a * 2.0 + slot) + 0.5 * charge, Math.sin(a) * r);
		ghost.rot = new org.joml.Quaternionf().rotationY((float) -a).rotateX((float) (Math.PI / 2.0 - 0.5)).rotateZ(ghost.age * 0.3F);
	}

	private static List<LivingEntity> lane(ServerWorld world, PlayerEntity owner, Cast cast) {
		return PurgatorySkills.lane(world, owner, cast.from, cast.dir, GluttonyConfig.FEAST_LENGTH, GluttonyConfig.FEAST_WIDTH);
	}

	private static void finale(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		float level = KitchenEnchants.level(stack, KitchenEnchants.BANQUET_HOST);
		float final_ = GluttonyConfig.FEAST_FINAL + GluttonyConfig.HOST_BONUS * level + cast.stacks * 1.2F;
		Vec3d center = cast.from.add(cast.dir.multiply(GluttonyConfig.FEAST_LENGTH * 0.5));
		float healed = 0.0F;
		for (LivingEntity target : PurgatorySkills.around(world, owner, center, GluttonyConfig.FEAST_RADIUS)) {
			Stuns.free(target);
			target.timeUntilRegen = 0;
			float before = target.getHealth();
			if (GluttonySkills.strike(world, owner, stack, target, final_ * 0.4F, final_ * 0.6F)) {
				healed += Math.max(0.0F, before - target.getHealth()) * GluttonyConfig.FEAST_HEAL;
				if (target.isAlive()) {
					Vec3d v = target.getVelocity();
					target.setVelocity(v.x, Math.max(v.y, 0.5), v.z);
					target.velocityModified = true;
					GluttonySkills.addBleed(world, owner, stack, target, GluttonyConfig.MAX_BLEED);
				}
			}
		}
		owner.heal(Math.min(GluttonyConfig.FEAST_HEAL_CAP, healed + 2.0F + cast.stacks * 0.5F));
		GluttonySkills.spendAllStacks(owner);
		GluttonySkills.refillAll(owner);
		for (int i = 0; i < 4; i++) { // 사방에서 거대한 칼날이 중심으로 꽂힌다.
			double a = Math.PI * 0.5 * i + Math.PI * 0.25;
			Vec3d start = center.add(Math.cos(a) * 9.0, 7.0, Math.sin(a) * 9.0);
			org.joml.Vector3f dirv = new org.joml.Vector3f((float) (center.x - start.x), (float) (center.y + 1.0 - start.y), (float) (center.z - start.z)).normalize();
			org.joml.Quaternionf aim = new org.joml.Quaternionf().rotationTo(new org.joml.Vector3f(0.0F, 1.0F, 0.0F), dirv);
			Phantoms.spawn(world, FryingPanMod.GLUTTONY_SILVERWARE, Phantoms.C, start, aim, 6.0F, 7, ghost -> {
				ghost.pos = start.lerp(center.add(0.0, 1.0, 0.0), Math.min(1.0, ghost.age / 5.0));
			});
		}
		for (int i = 0; i < 4; i++) { // 교차하는 거대한 식기의 폭발
			double a = Math.PI * 0.5 * i + Math.PI * 0.25;
			for (double r = 0.5; r <= GluttonyConfig.FEAST_RADIUS; r += 1.5) {
				world.spawnParticles(ParticleTypes.END_ROD, center.x + Math.cos(a) * r, center.y + 0.6, center.z + Math.sin(a) * r, 1, 0.05, 0.05, 0.05, 0.0);
				world.spawnParticles(ParticleTypes.WITCH, center.x + Math.cos(a) * r, center.y + 0.6, center.z + Math.sin(a) * r, 1, 0.1, 0.1, 0.1, 0.0);
			}
		}
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.6, center.z, 1, 0.0, 0.0, 0.0, 0.0);
		LegendFx.shockwave(world, center, GluttonyConfig.FEAST_RADIUS + 3.0, 8, 0.3, ParticleTypes.END_ROD, ParticleTypes.WITCH);
		LegendFx.pillar(world, center, 14.0, 1.2, ParticleTypes.END_ROD, ParticleTypes.WITCH);
		LegendFx.spiral(world, center, GluttonyConfig.FEAST_RADIUS * 0.6, 8.0, 3.0, ParticleTypes.END_ROD);
		LegendFx.burst(world, center.add(0.0, 1.0, 0.0), 80, 0.7, ParticleTypes.END_ROD);
		LegendFx.burst(world, center.add(0.0, 1.0, 0.0), 40, 0.5, ParticleTypes.WITCH);
		LegendFx.slam(world, center, 1.5F);
		world.spawnParticles(ParticleTypes.HEART, owner.getX(), owner.getBodyY(1.1), owner.getZ(), 6, 0.5, 0.5, 0.5, 0.0);
		ShearSkills.play(world, center, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.6F, 0.6F);
		ShearSkills.play(world, center, SoundEvents.BLOCK_ANVIL_LAND, 1.4F, 0.5F);
		ShearSkills.play(world, cast.from, SoundEvents.ENTITY_PLAYER_BURP, 1.0F, 0.5F);
		HitFeel.shake(owner, 2.0F);
	}
}
