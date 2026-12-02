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
 * F: 인페르노 로티세리. 꼬챙이를 돌리며 앞으로 쉬지 않고 찌르고, 몸 둘레에 불꽃 소용돌이가 적을 쓸어 담다가,
 * 모아 둔 열기를 큰 화염 폭발로 터뜨려 날려 버린다.
 */
public final class SkewerInferno {
	private static final class Cast {
		PlayerEntity owner;
		ServerWorld world;
		ItemStack stack;
		Vec3d dir;
		int heat;
		int age;
	}

	private static final Map<UUID, Cast> CASTS = new HashMap<>();

	private SkewerInferno() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(SkewerInferno::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !SkewerSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.ROTISSERIE_SKEWER);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.skewer_inferno_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.ROTISSERIE_SKEWER, SkewerConfig.INFERNO_COOLDOWN
				- SkewerConfig.INFERNO_COOLDOWN_CUT * KitchenEnchants.level(stack, KitchenEnchants.INFERNO_SPIT));
		SkewerSkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		Vec3d look = player.getRotationVector();
		cast.dir = new Vec3d(look.x, 0.0, look.z).normalize();
		cast.heat = SkewerSkills.heat(player);
		CASTS.put(player.getUuid(), cast);
		SkewerSkills.spendAll(player);
		SkewerSkills.send(player, SkewerAnim.INFERNO);
		player.sendMessage(Text.translatable("message.fryingpan.skewer_inferno").formatted(Formatting.GOLD, Formatting.BOLD), true);
		ShearSkills.play(world, player.getPos(), SoundEvents.ENTITY_BLAZE_SHOOT, 1.0F, 0.7F);
		ShearSkills.play(world, player.getPos(), SoundEvents.ITEM_FIRECHARGE_USE, 1.0F, 0.8F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 멈춘다. (재사용 대기는 그대로)
			if (owner.isRemoved() || owner.getWorld() != cast.world || !SkewerSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				SkewerSkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		if (age <= 4) { // 몸을 실어 한 걸음 파고든다.
			Vec3d v = owner.getVelocity();
			owner.setVelocity(cast.dir.x * 0.5, v.y, cast.dir.z * 0.5);
			owner.velocityModified = true;
		}
		if (age <= SkewerConfig.SPIN_TICKS) {
			whirl(cast, age);
			if (age % SkewerConfig.SPIN_EVERY == 0) {
				int hits = SkewerSkills.thrust(world, owner, cast.stack, SkewerConfig.SPIN_REACH, SkewerConfig.SPIN_DAMAGE,
						1.0F, cast.heat);
				SkewerSkills.streak(world, owner, SkewerConfig.SPIN_REACH, true);
				if (hits > 0) {
					cast.heat = Math.min(SkewerConfig.MAX_HEAT, cast.heat + 1); // 찌를수록 열기가 쌓인다.
					Vec3d tip = owner.getEyePos().add(owner.getRotationVector().multiply(SkewerConfig.SPIN_REACH - 1.0));
					ShearSkills.play(world, tip, SoundEvents.ITEM_TRIDENT_HIT, 0.7F, 1.0F + (age % 4) * 0.12F);
					HitFeel.shake(owner, 0.3F);
				}
			}
		}
		if (age >= SkewerConfig.BLAST_AT) {
			blast(cast);
			return false;
		}
		return true;
	}

	/** 몸 둘레를 도는 불꽃 소용돌이: 가까운 적을 쓸어 담는다. */
	private static void whirl(Cast cast, int age) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		Vec3d c = owner.getPos();
		for (int arm = 0; arm < 3; arm++) {
			double a = age * 0.55 + arm * Math.PI * 2.0 / 3.0;
			for (int i = 1; i <= 3; i++) {
				double r = SkewerConfig.WHIRL_RADIUS * i / 3.0;
				double aa = a - i * 0.35;
				world.spawnParticles(ParticleTypes.FLAME, c.x + Math.cos(aa) * r, c.y + 0.6 + i * 0.25, c.z + Math.sin(aa) * r,
						1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		if (age % SkewerConfig.WHIRL_EVERY == 0) {
			for (LivingEntity target : BasketSkills.around(world, owner, c, SkewerConfig.WHIRL_RADIUS)) {
				if (SkewerSkills.sear(world, owner, cast.stack, target, SkewerConfig.WHIRL_DAMAGE) && target.isAlive()) {
					target.setOnFireFor(2);
					Vec3d pull = c.subtract(target.getPos()); // 소용돌이에 살짝 휘말린다.
					target.setVelocity(target.getVelocity().add(pull.x * 0.04, 0.03, pull.z * 0.04));
					target.velocityModified = true;
				}
			}
			ShearSkills.play(world, c, SoundEvents.ITEM_FIRECHARGE_USE, 0.4F, 1.4F);
		}
	}

	private static void blast(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		SkewerSkills.send(owner, SkewerAnim.BLAST);
		Vec3d c = owner.getPos();
		double radius = SkewerConfig.BLAST_RADIUS + SkewerConfig.BLAST_PER_HEAT * cast.heat;
		float damage = SkewerConfig.BLAST_DAMAGE + SkewerConfig.BLAST_PER_HEAT_DAMAGE * cast.heat
				+ SkewerConfig.INFERNO_BONUS * KitchenEnchants.level(stack, KitchenEnchants.INFERNO_SPIT);
		boolean any = false;
		for (LivingEntity target : BasketSkills.around(world, owner, c, radius)) {
			Stuns.free(target);
			target.timeUntilRegen = 0;
			if (!Strikes.hit(world, owner, stack, target, damage)) {
				continue;
			}
			any = true;
			if (!target.isAlive()) {
				continue;
			}
			target.setOnFireFor(SkewerConfig.BURN_SECONDS + 2);
			Vec3d away = target.getPos().subtract(c);
			double len = Math.max(0.1, Math.hypot(away.x, away.z));
			Strikes.knockback(world, owner, stack, target, SkewerConfig.BLAST_KNOCK, away.x / len, away.z / len);
			SkewerSkills.weaken(world, target);
			Stuns.stunOnLanding(world, target, 1, SkewerConfig.BLAST_STUN);
		}
		LegendFx.ring(world, c, radius * 0.5, 24, 0.3, ParticleTypes.FLAME);
		LegendFx.ring(world, c, radius * 0.8, 32, 0.3, ParticleTypes.FLAME);
		LegendFx.ring(world, c, radius, 40, 0.3, ParticleTypes.LARGE_SMOKE);
		world.spawnParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.6, c.z, 3, radius * 0.3, 0.3, radius * 0.3, 0.0);
		world.spawnParticles(ParticleTypes.LAVA, c.x, c.y + 0.8, c.z, 10, radius * 0.3, 0.4, radius * 0.3, 0.0);
		LegendFx.slam(world, c, 0.8F);
		ShearSkills.play(world, c, SoundEvents.ENTITY_BLAZE_SHOOT, 1.2F, 0.6F);
		HitFeel.shake(owner, any ? 1.3F : 0.6F);
	}
}
