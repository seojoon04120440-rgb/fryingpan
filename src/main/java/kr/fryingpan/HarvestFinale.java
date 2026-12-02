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
 * F: 최후의 추수 — 사신 강림. 등 뒤에 거대한 사신이 일어서 초거대 낫을 치켜들고,
 * 그 낫이 앞쪽 광역을 내려벤다. 쌓인 수확 스택과 출혈이 한꺼번에 거두어지고, 입힌 피해의 일부가 체력으로 돌아온다.
 */
public final class HarvestFinale {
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

	private HarvestFinale() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(HarvestFinale::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> CASTS.clear());
	}

	public static boolean isActive(PlayerEntity player) {
		Cast cast = CASTS.get(player.getUuid());
		return cast != null && cast.owner == player;
	}

	static void tryStart(PlayerEntity player) {
		if (!(player.getWorld() instanceof ServerWorld world) || !HarvestSkills.usable(player) || isActive(player)
				|| TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int left = SkillCooldowns.remaining(player, FryingPanMod.BANQUET_HARVESTER);
		if (left > 0) {
			player.sendMessage(Text.translatable("message.fryingpan.harvest_finale_wait", (left + 19) / 20)
					.formatted(Formatting.RED), true);
			return;
		}
		ItemStack stack = player.getMainHandStack();
		SkillCooldowns.start(player, FryingPanMod.BANQUET_HARVESTER, HarvestConfig.FINALE_COOLDOWN
				- HarvestConfig.GRIM_CUT * KitchenEnchants.level(stack, KitchenEnchants.GRIM_HARVEST));
		HarvestSkills.cancel(player);
		Cast cast = new Cast();
		cast.owner = player;
		cast.world = world;
		cast.stack = stack;
		cast.center = player.getPos();
		cast.dir = HarvestPhantoms.forward(player);
		CASTS.put(player.getUuid(), cast);
		cast.ghosts = HarvestPhantoms.finale(world, player, cast.center, cast.dir, HarvestConfig.FINALE_CHARGE,
				HarvestConfig.FINALE_FALL, LINGER);
		HarvestSkills.busy(player, HarvestConfig.FINALE_CHARGE + HarvestConfig.FINALE_FALL + LINGER);
		HarvestSkills.send(player, HarvestAnim.FINALE);
		HarvestSkills.markDirty(player);
		HarvestSkills.refresh(player);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE,
				HarvestConfig.FINALE_CHARGE + HarvestConfig.FINALE_FALL, 1, false, true, true));
		player.sendMessage(Text.translatable("message.fryingpan.harvest_finale").formatted(Formatting.DARK_RED, Formatting.BOLD), true);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BEACON_ACTIVATE, 1.4F, 0.5F);
		ShearSkills.play(world, cast.center, SoundEvents.ENTITY_WITHER_SPAWN, 0.6F, 0.5F);
		ShearSkills.play(world, cast.center, SoundEvents.BLOCK_BELL_USE, 1.2F, 0.4F);
	}

	private static void tick(MinecraftServer server) {
		for (Cast cast : List.copyOf(CASTS.values())) {
			PlayerEntity owner = cast.owner;
			// 바꿔 들거나 죽거나 기절하면 멈춘다. (재사용 대기는 그대로)
			if (owner.isRemoved() || owner.getWorld() != cast.world || !HarvestSkills.usable(owner)
					|| owner.getMainHandStack() != cast.stack || !update(cast)) {
				CASTS.remove(owner.getUuid(), cast);
				if (cast.ghosts != null) {
					for (Phantoms.Ghost ghost : cast.ghosts) {
						ghost.kill();
					}
				}
				HarvestSkills.markDirty(owner);
				HarvestSkills.refresh(owner);
			}
		}
	}

	private static boolean update(Cast cast) {
		int age = ++cast.age;
		ServerWorld world = cast.world;
		Vec3d c = cast.center;
		int impact = HarvestConfig.FINALE_CHARGE + HarvestConfig.FINALE_FALL;
		if (age < HarvestConfig.FINALE_CHARGE) { // 영혼이 사신의 낫으로 빨려 든다.
			double r = 7.0 * (1.0 - age / (double) HarvestConfig.FINALE_CHARGE) + 1.0;
			world.spawnParticles(ParticleTypes.SOUL, c.x, c.y + 1.0, c.z, 5, r * 0.5, 0.8, r * 0.5, 0.06);
			world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x - cast.dir.x * 3.4, c.y + 4.0, c.z - cast.dir.z * 3.4, 2, 0.8, 1.6, 0.8, 0.02);
			if (age % 5 == 0) {
				ShearSkills.play(world, c, SoundEvents.ENTITY_WARDEN_HEARTBEAT, 1.2F, 0.5F + age * 0.01F);
			}
		}
		if (age == HarvestConfig.FINALE_CHARGE) {
			ShearSkills.play(world, c, SoundEvents.ITEM_TRIDENT_RIPTIDE_1, 1.4F, 0.5F);
			ShearSkills.play(world, c, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 0.5F, 1.4F);
		}
		if (age == impact) {
			harvest(cast);
		}
		return age < impact + LINGER;
	}

	private static void harvest(Cast cast) {
		ServerWorld world = cast.world;
		PlayerEntity owner = cast.owner;
		ItemStack stack = cast.stack;
		int level = KitchenEnchants.level(stack, KitchenEnchants.GRIM_HARVEST);
		int stacks = HarvestSkills.stacks(owner);
		float total = 0.0F;
		for (LivingEntity target : PurgatorySkills.lane(world, owner, cast.center, cast.dir, HarvestConfig.FINALE_LENGTH, HarvestConfig.FINALE_WIDTH)) {
			int bleeding = HarvestSkills.takeBleed(target);
			float damage = HarvestConfig.FINALE_DAMAGE + HarvestConfig.GRIM_BONUS * level
					+ HarvestConfig.FINALE_PER_STACK * stacks + HarvestConfig.FINALE_PER_BLEED * bleeding;
			Stuns.free(target);
			float before = target.getHealth();
			if (!HarvestSkills.strike(world, owner, stack, target, damage * 0.4F, damage * 0.6F, 0)) {
				continue;
			}
			total += Math.max(0.0F, before - (target.isAlive() ? target.getHealth() : 0.0F));
			if (!target.isAlive()) {
				continue;
			}
			Vec3d v = target.getVelocity();
			target.setVelocity(v.x, Math.max(v.y, 0.5), v.z);
			target.velocityModified = true;
			Vec3d away = target.getPos().subtract(cast.center);
			Strikes.knockback(world, owner, stack, target, 0.6, away.x, away.z);
			Stuns.stunOnLanding(world, target, 1, 30);
			Vec3d at = target.getBoundingBox().getCenter();
			world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 10 + bleeding * 2, 0.4, 0.5, 0.4, 0.0);
			world.spawnParticles(ParticleTypes.SOUL, at.x, at.y, at.z, 12, 0.4, 0.5, 0.4, 0.15);
		}
		HarvestSkills.spendStacks(owner, stacks);
		owner.heal(Math.min(HarvestConfig.FINALE_HEAL_CAP, total * HarvestConfig.FINALE_HEAL));
		HarvestPhantoms.finaleImpact(world, cast.center, cast.dir, HarvestConfig.FINALE_LENGTH);
		for (double d = 1.5; d <= HarvestConfig.FINALE_LENGTH; d += 1.7) { // 낫이 훑은 자리를 따라 영혼 기둥이 솟는다.
			Vec3d spot = cast.center.add(cast.dir.multiply(d));
			LegendFx.later(world, (int) (d / 1.7), () -> {
				LegendFx.pillar(world, spot, 6.0, 0.5, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SCULK_SOUL);
				LegendFx.burst(world, spot.add(0.0, 0.5, 0.0), 8, 0.35, ParticleTypes.SOUL);
			});
		}
		Vec3d mid = cast.center.add(cast.dir.multiply(HarvestConfig.FINALE_LENGTH * 0.5));
		world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, mid.x, mid.y + 0.6, mid.z, 1, 0.0, 0.0, 0.0, 0.0);
		LegendFx.shockwave(world, mid, HarvestConfig.FINALE_WIDTH + 3.0, 8, 0.3, ParticleTypes.SOUL_FIRE_FLAME, ParticleTypes.SCULK_SOUL);
		LegendFx.burst(world, mid.add(0.0, 1.0, 0.0), 80, 0.8, ParticleTypes.SOUL);
		LegendFx.slam(world, mid, 1.4F);
		ShearSkills.play(world, mid, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), 1.6F, 0.5F);
		ShearSkills.play(world, mid, SoundEvents.ENTITY_WITHER_BREAK_BLOCK, 1.0F, 0.5F);
		ShearSkills.play(world, mid, SoundEvents.ITEM_TRIDENT_THUNDER, 1.0F, 0.6F);
		ShearSkills.play(world, mid, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.6F, 0.3F);
		HitFeel.shake(owner, 2.0F);
	}
}
