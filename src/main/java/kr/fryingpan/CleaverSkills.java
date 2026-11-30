package kr.fryingpan;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** 중식도 3단 콤보, 출혈 폭발(손질 완료), 발도 일섬 */
public final class CleaverSkills {
	private static final class State {
		PlayerEntity player;
		int step;
		boolean pending;       // 한 칼질이 아직 맞지 않음
		boolean charged;
		int chain;
		int lastHit = -1000;
		int safeUntil;         // 돌진 무적
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private CleaverSkills() {
	}

	static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof PlayerEntity player) || source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
				return true;
			}
			State state = STATES.get(player.getUuid());
			return state == null || state.player != player || player.getServer() == null
					|| player.getServer().getTicks() >= state.safeUntil;
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> STATES.clear());
	}

	private static State state(PlayerEntity player) {
		State state = STATES.get(player.getUuid());
		if (state == null || state.player != player) {
			state = new State();
			state.player = player;
			STATES.put(player.getUuid(), state);
		}
		return state;
	}

	/** 클라이언트가 칼을 휘둘렀다고 알려 왔다. 바로 뒤에 공격 패킷이 온다. */
	static void swing(PlayerEntity player, int step) {
		if (!(player.getWorld() instanceof ServerWorld world) || !player.isAlive() || player.isSpectator()
				|| !player.getMainHandStack().isOf(FryingPanMod.CHINESE_CLEAVER) || player.isUsingItem()
				|| step < 0 || step > 2) {
			return;
		}
		State state = state(player);
		state.step = step;
		state.pending = true;
		CleaverFx.send(player, CleaverAnim.SLASH + step, false); // 본인 화면은 이미 재생 중
		CleaverFx.arc(world, player, step);
		CleaverFx.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.7F, step == 2 ? 0.7F : 1.3F);
	}

	/** 바닐라 공격 직전: 공격 게이지를 읽고, 3타라면 맞기 전에 방패를 깬다. */
	public static void beforeAttack(PlayerEntity player, Entity target) {
		if (!(player.getWorld() instanceof ServerWorld world)
				|| !player.getMainHandStack().isOf(FryingPanMod.CHINESE_CLEAVER)) {
			return;
		}
		State state = state(player);
		state.charged = player.getAttackCooldownProgress(0.5F) >= CleaverConfig.CHARGED;
		if (state.charged && state.pending && state.step == 2 && state.chain == 2
				&& world.getServer().getTicks() - state.lastHit <= CleaverConfig.COMBO_WINDOW
				&& target instanceof LivingEntity living && mayHit(player, living)) {
			breakGuard(world, living);
		}
	}

	private static boolean mayHit(PlayerEntity player, LivingEntity target) {
		return !player.isTeammate(target)
				&& (!(target instanceof PlayerEntity other) || player.shouldDamagePlayer(other));
	}

	/** 방패나 가드 자세를 강제로 풀고 잠시 다시 못 들게 한다. */
	private static void breakGuard(ServerWorld world, LivingEntity target) {
		if (!target.isUsingItem()) {
			return;
		}
		ItemStack guard = target.getActiveItem();
		if (target instanceof PlayerEntity player) {
			player.getItemCooldownManager().set(guard, CleaverConfig.GUARD_BREAK_TICKS);
		}
		target.stopUsingItem();
		CleaverFx.play(world, target.getPos(), SoundEvents.ITEM_SHIELD_BREAK, 0.9F, 1.1F);
	}

	static void onMeleeHit(ServerWorld world, PlayerEntity player, ItemStack cleaver, LivingEntity target) {
		cut(world, player, cleaver, target);
		State state = state(player);
		if (!state.pending || !state.charged) {
			return;
		}
		state.pending = false;
		int now = world.getServer().getTicks();
		if (now - state.lastHit > CleaverConfig.COMBO_WINDOW) {
			state.chain = 0;
		}
		state.lastHit = now;
		if (state.step == 0) {
			state.chain = 1;
		} else if (state.step == state.chain) {
			state.chain++;
		} else {
			state.chain = 0;
		}
		if (state.chain >= 3) {
			state.chain = 0;
			chop(world, player, cleaver, target);
		}
	}

	/** 칼에 맞은 대상: 출혈이 다 쌓였으면 터뜨리고, 아니면 한 겹 쌓는다. */
	private static void cut(ServerWorld world, PlayerEntity player, ItemStack cleaver, LivingEntity target) {
		Vec3d at = target.getBoundingBox().getCenter();
		world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 6, 0.2, 0.3, 0.2, 0.0);
		if (CleaverBleed.stacks(target) < CleaverConfig.BLEED_MAX) {
			CleaverBleed.add(world, player, level(cleaver), target, 1);
			return;
		}
		int butcher = KitchenEnchants.level(cleaver, KitchenEnchants.BUTCHER);
		CleaverBleed.clear(target);
		CleaverBleed.damage(world, player, target,
				CleaverConfig.BURST_DAMAGE + CleaverConfig.BUTCHER_BURST * butcher);
		player.heal(CleaverConfig.BURST_HEAL + CleaverConfig.BUTCHER_HEAL * butcher);
		world.spawnParticles(CleaverFx.RED, at.x, at.y, at.z, 35, 0.4, 0.5, 0.4, 0.0);
		world.spawnParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 3, 0.3, 0.3, 0.3, 0.0);
		world.spawnParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.8, player.getZ(), 2, 0.3, 0.1, 0.3, 0.0);
		CleaverFx.play(world, at, SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.0F, 0.6F);
		player.sendMessage(net.minecraft.text.Text.translatable("message.fryingpan.trimmed")
				.formatted(net.minecraft.util.Formatting.RED), true);
	}

	static CleaverBleed.ItemStackLevel level(ItemStack cleaver) {
		return new CleaverBleed.ItemStackLevel(KitchenEnchants.level(cleaver, KitchenEnchants.DEEP_CUT));
	}

	/** 3타: 바닥이 갈라지며 앞쪽 직선의 적들에게 1.6배 피해 */
	private static void chop(ServerWorld world, PlayerEntity player, ItemStack cleaver, LivingEntity primary) {
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		float damage = (float) CleaverConfig.ATTACK_DAMAGE * CleaverConfig.CHOP_MULTIPLIER;
		if (primary.isAlive()) { // 직접 맞은 대상은 배율만큼 더
			primary.timeUntilRegen = 0;
			Strikes.hit(world, player, cleaver, primary, damage - (float) CleaverConfig.ATTACK_DAMAGE);
		}
		Box area = player.getBoundingBox().expand(CleaverConfig.CHOP_RANGE + 1.0);
		for (LivingEntity target : Targets.find(world, player, area, true)) {
			Vec3d to = target.getPos().subtract(player.getPos());
			double along = to.x * forward.x + to.z * forward.z;
			double aside = Math.abs(to.x * forward.z - to.z * forward.x);
			if (target == primary || !mayHit(player, target) || along < 0.0
					|| along > CleaverConfig.CHOP_RANGE + target.getWidth() / 2.0
					|| aside > CleaverConfig.CHOP_HALF_WIDTH + target.getWidth() / 2.0 || Math.abs(to.y) > 2.0) {
				continue;
			}
			breakGuard(world, target);
			target.timeUntilRegen = 0;
			if (Strikes.hit(world, player, cleaver, target, damage)) {
				cut(world, player, cleaver, target);
				Strikes.knockback(world, player, cleaver, target, 0.7, forward.x, forward.z);
			}
		}
		HitFeel.shake(player, 1.6F);
		CleaverFx.crack(world, player.getPos(), forward, CleaverConfig.CHOP_RANGE);
		CleaverFx.play(world, player.getPos(), SoundEvents.BLOCK_ANVIL_LAND, 0.6F, 1.4F);
		CleaverFx.play(world, player.getPos(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT, 1.0F, 0.8F);
	}

	static void chargeTick(ServerWorld world, PlayerEntity player, int elapsed) {
		if (elapsed == CleaverConfig.CHARGE_TICKS) {
			Vec3d flat = Vec3d.fromPolar(0.0F, player.getYaw());
			Vec3d side = Vec3d.fromPolar(0.0F, player.getYaw() + 90.0F);
			Vec3d at = player.getPos().add(flat.multiply(0.9)).add(side.multiply(0.55)).add(0.0, 0.75, 0.0);
			world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.12, 0.08, 0.12, 0.25);
			world.spawnParticles(CleaverFx.SILVER, at.x, at.y, at.z, 5, 0.15, 0.1, 0.15, 0.0);
			CleaverFx.play(world, player.getPos(), SoundEvents.BLOCK_ANVIL_PLACE, 0.5F, 2.0F);
			CleaverFx.play(world, player.getPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.2F, 1.8F);
		}
	}

	/** 바라보는 방향으로 순간 돌진하며 지나가는 모든 적을 벤다. */
	static void dash(ServerWorld world, PlayerEntity player, ItemStack cleaver) {
		if (!player.isAlive() || TongsSkills.isHeld(player) || player.hasVehicle()) {
			return;
		}
		int quick = KitchenEnchants.level(cleaver, KitchenEnchants.QUICK_DRAW);
		State state = state(player);
		state.safeUntil = world.getServer().getTicks() + CleaverConfig.DASH_INVULNERABLE;
		Vec3d forward = Vec3d.fromPolar(0.0F, player.getYaw());
		Vec3d start = player.getPos();
		Box body = player.getBoundingBox();
		Vec3d moved = Vec3d.ZERO;
		Set<LivingEntity> crossed = new LinkedHashSet<>();
		// 반 칸씩 나아가며 벽에 막히면 멈춘다. 한 칸 턱은 올라간다.
		for (double d = 0.5; d <= CleaverConfig.DASH_RANGE + 0.001; d += 0.5) {
			Vec3d next = new Vec3d(forward.x * d, moved.y, forward.z * d);
			if (!world.isSpaceEmpty(player, body.offset(next))) {
				next = next.add(0.0, 1.0, 0.0);
				if (!world.isSpaceEmpty(player, body.offset(next))) {
					break;
				}
			}
			moved = next;
			crossed.addAll(Targets.find(world, player, body.offset(moved).expand(1.0, 0.5, 1.0), false));
		}
		// 도착점 바로 앞의 적까지 벤다.
		crossed.addAll(Targets.find(world, player, body.offset(moved.add(forward)).expand(0.6, 0.5, 0.6), false));
		Vec3d end = start.add(moved);
		for (double t = 0.0; t <= 1.0; t += 0.06) {
			Vec3d at = start.lerp(end, t).add(0.0, 1.0, 0.0);
			world.spawnParticles(CleaverFx.SILVER, at.x, at.y, at.z, 3, 0.1, 0.25, 0.1, 0.0);
			world.spawnParticles(CleaverFx.RED, at.x, at.y - 0.2, at.z, 2, 0.1, 0.1, 0.1, 0.0);
		}
		player.requestTeleport(end.x, end.y, end.z);
		player.onLanding();
		float damage = CleaverConfig.DASH_DAMAGE + CleaverConfig.QUICK_DRAW_DAMAGE * quick;
		for (LivingEntity target : crossed) {
			if (!mayHit(player, target)) {
				continue;
			}
			target.timeUntilRegen = 0;
			if (Strikes.hit(world, player, cleaver, target, damage)) {
				CleaverBleed.add(world, player, level(cleaver), target, CleaverConfig.DASH_BLEED);
				Vec3d at = target.getBoundingBox().getCenter();
				world.spawnParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		player.getItemCooldownManager().set(cleaver,
				CleaverConfig.DASH_COOLDOWN - CleaverConfig.QUICK_DRAW_TICKS * quick);
		CleaverFx.send(player, CleaverAnim.DASH, true);
		CleaverFx.play(world, end, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.2F, 0.7F);
		CleaverFx.play(world, end, SoundEvents.ITEM_TRIDENT_THROW, 1.0F, 1.4F);
	}
}
