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
public final class TwinFinale {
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

	private TwinFinale() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(TwinFinale::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !TwinSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.TWIN_CARVERS);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.twin_finale_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.TWIN_CARVERS, TwinConfig.FINALE_COOLDOWN
				- TwinConfig.NIGHTS_CUT * KitchenEnchants.level(stack, KitchenEnchants.THOUSAND_NIGHTS));
		TwinSkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.center = player.getPos();
		cast.dir = HarvestPhantoms.forward(player);
		CASTS.put(player.getUuid(), cast);
		cast.ghosts = TwinPhantoms.finale(world, player, cast.center, cast.dir, TwinConfig.FINALE_CHARGE,
				TwinConfig.FINALE_FALL, LINGER);
		TwinSkills.busy(player, TwinConfig.FINALE_CHARGE + TwinConfig.FINALE_FALL + LINGER);
		TwinSkills.send(player, TwinAnim.FINALE);
		TwinSkills.markDirty(player);
		TwinSkills.refresh(player);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,
				TwinConfig.FINALE_CHARGE + TwinConfig.FINALE_FALL, 1, false, true, true));
		player.sendMessage(Text.translatable("message.fryingpan.twin_finale").formatted(Formatting.DARK_PURPLE, Formatting.BOLD), true);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.4F, 0.6F);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BELL_USE, 1.2F, 0.5F);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, 1.2F, 0.6F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			if (owner.isRemoved() || owner.getWorld() != cast.world || !TwinSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				if (cast.ghosts != null) {
					for (Phantoms.Ghost ghost : cast.ghosts) {
						ghost.kill();
					}
				}
				TwinSkills.markDirty(owner);
				TwinSkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		Vec3d c = cast.center;
		int impact = TwinConfig.FINALE_CHARGE + TwinConfig.FINALE_FALL;
		if (age < TwinConfig.FINALE_CHARGE) { // 빛이 꺼지듯 어둠이 내리고 칼날이 모여든다.
			double r = 8.0 * (1.0 - age / (double) TwinConfig.FINALE_CHARGE) + 1.0;
			world.spawnParticles(ParticleTypes.SQUID_INK, c.x, c.y + 1.0, c.z, 6, r * 0.5, 0.9, r * 0.5, 0.03);
			world.spawnParticles(ParticleTypes.END_ROD, c.x, c.y + 1.4, c.z, 2, r * 0.4, 0.9, r * 0.4, 0.03);
			if (age % 5 == 0) {
				ShearSkills.play(world, c, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.1F, 0.6F + age * 0.01F);
			}
		}
		if (age >= TwinConfig.FLURRY_FROM && age < impact && (age - TwinConfig.FLURRY_FROM) % TwinConfig.FLURRY_EVERY == 0) {
			flurry(cast, age);
		}
		if (age == TwinConfig.FINALE_CHARGE) {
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
		TwinPhantoms.flurry(world, cast.center, TwinConfig.FLURRY_RADIUS, age);
		for (LivingEntity target : PurgatorySkills.around(world, owner, cast.center, TwinConfig.FLURRY_RADIUS)) {
			target.timeUntilRegen = 0;
			if (TwinSkills.strike(world, owner, cast.stack, target, 0.0F, TwinConfig.FLURRY_PIERCE, 0) && target.isAlive()) {
				TwinSkills.bleed(world, owner, cast.stack, target);
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 3, 0.3, 0.4, 0.3, 0.0);
				world.spawnParticles(ParticleTypes.ENCHANTED_HIT, at.x, at.y, at.z, 2, 0.3, 0.4, 0.3, 0.1);
			}
		}
		ShearSkills.play(world, cast.center, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7F, 0.8F + (age % 6) * 0.12F);
	}

	private static void execute(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		int level = KitchenEnchants.level(stack, KitchenEnchants.THOUSAND_NIGHTS);
		int stacks = TwinSkills.stacks(owner);
		for (LivingEntity target : PurgatorySkills.lane(world, owner, cast.center, cast.dir, TwinConfig.FINALE_LENGTH, TwinConfig.FINALE_WIDTH)) {
			int bleeding = TwinSkills.takeBleed(target);
			float damage = TwinConfig.FINALE_DAMAGE + TwinConfig.NIGHTS_BONUS * level
					+ TwinConfig.FINALE_PER_STACK * stacks + TwinConfig.FINALE_PER_BLEED * bleeding;
			Stuns.free(target);
			boolean low = target.getHealth() <= target.getMaxHealth() * TwinConfig.EXEC_BELOW;
			if (low) {
				damage *= TwinConfig.EXEC_MULT;
			}
			// 처형: 체력이 낮은 적은 모든 피해가 방어구를 무시하고 들어간다.
			float base = low ? 0.0F : damage * 0.4F;
			float cut = low ? damage : damage * 0.6F;
			if (!TwinSkills.strike(world, owner, stack, target, base, cut, 0) || !target.isAlive()) {
				continue;
			}
			Vec3d v = target.getVelocity();
			target.setVelocity(v.x, Math.max(v.y, 0.45), v.z);
			target.velocityModified = true;
			Vec3d away = target.getPos().subtract(cast.center);
			Strikes.knockback(world, owner, stack, target, 0.5, away.x, away.z);
			Stuns.stunOnLanding(world, target, 1, 30);
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 10 + bleeding * 2, 0.4, 0.5, 0.4, 0.0);
			world.spawnParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 10, 0.4, 0.5, 0.4, 0.15);
		}
		TwinSkills.spendStacks(owner, stacks);
		TwinPhantoms.finaleImpact(world, cast.center, cast.dir, TwinConfig.FINALE_LENGTH);
		for (double d = 1.5; d <= TwinConfig.FINALE_LENGTH; d += 1.7) { // 교차한 칼날이 훑은 자리를 따라 빛기둥이 솟는다.
			Vec3d spot = cast.center.add(cast.dir.multiply(d));
			LegendFx.later(world, (int) (d / 1.7), () -> {
				LegendFx.pillar(world, spot, 6.0, 0.5, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.END_ROD);
				LegendFx.burst(world, spot.add(0.0, 0.5, 0.0), 8, 0.35, ParticleTypes.END_ROD);
			});
		}
		Vec3d mid = cast.center.add(cast.dir.multiply(TwinConfig.FINALE_LENGTH * 0.5));
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, mid.x, mid.y + 0.6, mid.z, 1, 0.0, 0.0, 0.0, 0.0);
		LegendFx.shockwave(world, mid, TwinConfig.FINALE_WIDTH + 3.0, 8, 0.3, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.END_ROD);
		LegendFx.burst(world, mid.add(0.0, 1.0, 0.0), 80, 0.8, ParticleTypes.END_ROD);
		LegendFx.slam(world, mid, 1.4F);
		ShearSkills.play(world, mid, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.5F, 0.6F);
		ShearSkills.play(world, mid, SoundEvents.ITEM_TRIDENT_THUNDER, 1.0F, 0.7F);
		ShearSkills.play(world, mid, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.6F, 0.3F);
		ShearSkills.play(world, mid, SoundEvents.BLOCK_AMETHYST_BLOCK_BREAK, 1.4F, 0.5F);
		HitFeel.shake(owner, 2.0F);
	}
}
