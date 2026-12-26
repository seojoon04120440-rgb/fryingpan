package com.forearm_saw_gauntlet.combat;

import com.forearm_saw_gauntlet.ForearmSawGauntletMod;
import com.forearm_saw_gauntlet.GauntletConfig;
import com.forearm_saw_gauntlet.item.ForearmSawGauntletItem;
import com.forearm_saw_gauntlet.item.GauntletPhase;
import com.forearm_saw_gauntlet.network.ModPackets;
import com.forearm_saw_gauntlet.network.ModPackets.Fx;
import com.forearm_saw_gauntlet.registry.ModItems;
import com.forearm_saw_gauntlet.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AllayEntity;
import net.minecraft.entity.passive.GolemEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Arm;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 서버 쪽 상태 전환과 전투 판정 전부. 클라이언트는 입력만 보내고 결과를 받는다. */
public final class GauntletCombat {
	public static final RegistryKey<DamageType> SAW_DAMAGE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, ForearmSawGauntletMod.id("saw"));
	/** 휘두르는 쪽: 오른팔 바깥으로, 왼팔 바깥으로, 되돌아 베기(왼손에 물건이 있을 때). */
	public static final int RIGHT = 0, LEFT = 1, BACK = 2;

	private static final Map<UUID, Runtime> RUNTIMES = new HashMap<>();
	private static final Map<LivingEntity, Freeze> FROZEN = new HashMap<>();

	private GauntletCombat() {
	}

	/** 저장하지 않는 플레이어별 진행 상태. */
	private static final class Runtime {
		GauntletPhase phase = GauntletPhase.RETRACTED;
		int hold;
		int cooldown;
		int dashCooldown;
		int dash;
		Vec3d dashFrom;
		int swing = -1;
		int swingSide;
		int swingGap;
		int overload;
		/** 이번 동작에서 맞은 횟수. */
		final Map<Integer, Integer> struck = new HashMap<>();
		boolean dirty = true;
		int syncTimer;
		int lastId;
	}

	private static final class Freeze {
		int ticks;
		final Vec3d after;

		Freeze(int ticks, Vec3d after) {
			this.ticks = ticks;
			this.after = after;
		}
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(GauntletCombat::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> RUNTIMES.remove(handler.player.getUuid()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			RUNTIMES.clear();
			FROZEN.clear();
		});
		EntityTrackingEvents.START_TRACKING.register((tracked, viewer) -> {
			if (tracked instanceof ServerPlayerEntity owner && RUNTIMES.containsKey(owner.getUuid())) {
				send(owner, viewer, runtime(owner));
			}
		});
	}

	private static Runtime runtime(ServerPlayerEntity player) {
		return RUNTIMES.computeIfAbsent(player.getUuid(), id -> new Runtime());
	}

	public static GauntletPhase phase(ServerPlayerEntity player) {
		Runtime rt = RUNTIMES.get(player.getUuid());
		return rt == null ? GauntletPhase.RETRACTED : rt.phase;
	}

	public static int cooldown(ServerPlayerEntity player) {
		return runtime(player).cooldown;
	}

	private static boolean usable(ServerPlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && ForearmSawGauntletItem.isHeld(player);
	}

	// ---- 입력 ------------------------------------------------------------

	/** 우클릭: 접혀 있으면 펼치며 돌진, 펼쳐져 있으면 다시 돌진. */
	public static void deployDash(ServerPlayerEntity player) {
		Runtime rt = runtime(player);
		if (!usable(player) || rt.phase == GauntletPhase.OVERLOADING || rt.cooldown > 0 || rt.dashCooldown > 0) {
			return;
		}
		if (rt.phase == GauntletPhase.RETRACTED) {
			rt.phase = GauntletPhase.DEPLOYED;
			rt.hold = GauntletConfig.HOLD_TICKS;
			ForearmSawGauntletItem.setDeployed(player.getMainHandStack(), true);
			sound(player, ModSounds.RATCHET_DEPLOY, 1f, 1f);
		}
		rt.dash = GauntletConfig.DASH_TICKS;
		rt.dashCooldown = GauntletConfig.DASH_COOLDOWN_TICKS;
		rt.dashFrom = player.getPos();
		rt.swing = -1;
		rt.struck.clear();
		rt.dirty = true;
		player.fallDistance = 0;
		sound(player, ModSounds.PISTON_EXTEND, 1f, 0.97f + player.getRandom().nextFloat() * 0.06f);
		fx(player, Fx.DASH, 0, List.of(), false);
	}

	/** 전개 중 좌클릭. */
	public static void swing(ServerPlayerEntity player, int side) {
		Runtime rt = runtime(player);
		// 지연으로 조금 일찍 도착한 입력은 받아 준다
		if (!usable(player) || rt.phase != GauntletPhase.DEPLOYED || rt.swingGap > 2) {
			return;
		}
		rt.dash = 0;
		rt.swing = 0;
		rt.swingSide = MathHelper.clamp(side, RIGHT, BACK);
		rt.swingGap = GauntletConfig.SWING_INTERVAL;
		rt.struck.clear();
		sound(player, ModSounds.SAW_SWING, 0.8f, 0.94f + player.getRandom().nextFloat() * 0.12f);
		fx(player, rt.swingSide == RIGHT ? Fx.SWING_RIGHT : rt.swingSide == LEFT ? Fx.SWING_LEFT : Fx.SWING_BACK, 0, List.of(), false);
	}

	/** 전개 중 Shift+우클릭. */
	public static void overload(ServerPlayerEntity player) {
		Runtime rt = runtime(player);
		if (!usable(player) || rt.phase != GauntletPhase.DEPLOYED) {
			return;
		}
		rt.phase = GauntletPhase.OVERLOADING;
		rt.overload = 0;
		rt.dash = 0;
		rt.swing = -1;
		rt.dirty = true;
		sound(player, ModSounds.OVERLOAD_CHARGE, 1f, 1f);
		fx(player, Fx.OVERLOAD_START, 0, List.of(), false);
	}

	private static void retract(ServerPlayerEntity player, Runtime rt) {
		rt.phase = GauntletPhase.RETRACTED;
		rt.hold = 0;
		rt.dash = 0;
		rt.swing = -1;
		rt.dashCooldown = 0;
		rt.cooldown = GauntletConfig.COOLDOWN_TICKS;
		rt.dirty = true;
		// 핫바의 바닐라 대기 표시도 함께 켠다
		player.getItemCooldownManager().set(ModItems.GAUNTLET, GauntletConfig.COOLDOWN_TICKS);
		if (ForearmSawGauntletItem.isHeld(player)) {
			ForearmSawGauntletItem.setDeployed(player.getMainHandStack(), false);
		}
		sound(player, ModSounds.RETRACT, 0.9f, 1f);
		fx(player, Fx.RETRACT, 0, List.of(), true);
	}

	// ---- 틱 --------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		for (ServerPlayerEntity player : List.copyOf(server.getPlayerManager().getPlayerList())) {
			Runtime rt = RUNTIMES.get(player.getUuid());
			if (rt != null) {
				tickPlayer(player, rt);
			}
		}
		Iterator<Map.Entry<LivingEntity, Freeze>> it = FROZEN.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<LivingEntity, Freeze> entry = it.next();
			LivingEntity target = entry.getKey();
			Freeze freeze = entry.getValue();
			if (target.isRemoved()) {
				it.remove();
			} else if (--freeze.ticks <= 0) {
				setMotion(target, freeze.after);
				it.remove();
			} else {
				setMotion(target, Vec3d.ZERO);
			}
		}
	}

	private static void tickPlayer(ServerPlayerEntity player, Runtime rt) {
		rt.cooldown = Math.max(0, rt.cooldown - 1);
		rt.dashCooldown = Math.max(0, rt.dashCooldown - 1);
		rt.swingGap = Math.max(0, rt.swingGap - 1);
		if (rt.phase.open()) {
			if (!usable(player)) {
				retract(player, rt);
			} else if (rt.phase == GauntletPhase.OVERLOADING) {
				tickOverload(player, rt);
			} else {
				tickDeployed(player, rt);
			}
		}
		// 리스폰하거나 차원을 옮기면 클라이언트의 번호가 바뀌므로 다시 보낸다
		if (rt.dirty || rt.lastId != player.getId() || ++rt.syncTimer >= 20 && (rt.phase.open() || rt.cooldown > 0)) {
			rt.dirty = false;
			rt.syncTimer = 0;
			rt.lastId = player.getId();
			send(player, null, rt);
		}
	}

	private static void tickDeployed(ServerPlayerEntity player, Runtime rt) {
		if (rt.dash > 0) {
			tickDash(player, rt);
		}
		if (rt.swing >= 0) {
			tickSwing(player, rt);
		}
		if (--rt.hold <= 0 && rt.dash <= 0 && rt.swing < 0) {
			retract(player, rt);
		}
	}

	/** 지난 위치와 지금 위치를 잇는 통로 안의 적을 꿰뚫는다. 한 돌진에 한 번씩만 맞는다. */
	private static void tickDash(ServerPlayerEntity player, Runtime rt) {
		rt.dash--;
		player.fallDistance = 0;
		Vec3d now = player.getPos(), from = rt.dashFrom.squaredDistanceTo(now) > 64 ? now : rt.dashFrom;
		rt.dashFrom = now;
		Vec3d look = flatLook(player);
		Box lane = player.getBoundingBox().union(player.getBoundingBox().offset(from.subtract(now))).stretch(look.multiply(0.9)).expand(GauntletConfig.DASH_REACH - 0.6, 0.35, GauntletConfig.DASH_REACH - 0.6);
		List<LivingEntity> hit = new ArrayList<>();
		for (LivingEntity target : targets(player, lane)) {
			if (rt.struck.putIfAbsent(target.getId(), 1) == null) {
				Vec3d side = away(player.getPos(), target, look).multiply(0.35).add(look.multiply(0.45)).add(0, 0.22, 0);
				strike(player, target, GauntletConfig.DASH_DAMAGE, side, GauntletConfig.DASH_HITSTOP);
				hit.add(target);
			}
		}
		if (!hit.isEmpty()) {
			gain(rt, hit.size());
			fx(player, Fx.DASH_HIT, GauntletConfig.DASH_HITSTOP, centers(hit), true);
			sound(player, ModSounds.DASH_IMPACT, 1f, 1f);
		}
	}

	/** 날이 지나가는 각도를 틱마다 나눠 판정한다. 정면의 적은 이웃한 두 틱에 걸쳐 두 번 갈린다. */
	private static void tickSwing(ServerPlayerEntity player, Runtime rt) {
		int t = rt.swing++;
		if (t < GauntletConfig.SWING_FROM) {
			return;
		}
		if (t > GauntletConfig.SWING_TO) {
			rt.swing = -1;
			return;
		}
		float f = (t - GauntletConfig.SWING_FROM) / (float) (GauntletConfig.SWING_TO - GauntletConfig.SWING_FROM);
		float angle = MathHelper.lerp(f, GauntletConfig.SWING_START_ANGLE, GauntletConfig.SWING_END_ANGLE);
		// 오른팔은 왼쪽에서 오른쪽으로, 왼팔과 되돌아 베기는 반대로
		boolean leftHanded = player.getMainArm() == Arm.LEFT;
		if (rt.swingSide != RIGHT ^ leftHanded) {
			angle = -angle;
		}
		Vec3d edge = Vec3d.fromPolar(0, player.getYaw() + angle);
		double limit = Math.cos(Math.toRadians(GauntletConfig.SWING_WIDTH));
		double reach = GauntletConfig.SWING_REACH;
		List<LivingEntity> hit = new ArrayList<>();
		for (LivingEntity target : targets(player, player.getBoundingBox().expand(reach, 1.2, reach))) {
			int count = rt.struck.getOrDefault(target.getId(), 0);
			if (count >= 2 || flatDistance(player.getPos(), target) > reach || away(player.getPos(), target, edge).dotProduct(edge) < limit) {
				continue;
			}
			rt.struck.put(target.getId(), count + 1);
			Vec3d push = edge.multiply(0.18).add(away(player.getPos(), target, edge).multiply(0.1)).add(0, 0.06, 0);
			strike(player, target, count == 0 ? GauntletConfig.SWING_DAMAGE : GauntletConfig.SWING_SECOND_DAMAGE, push, GauntletConfig.SWING_HITSTOP);
			hit.add(target);
		}
		if (!hit.isEmpty()) {
			gain(rt, hit.size());
			fx(player, Fx.HIT, GauntletConfig.SWING_HITSTOP, centers(hit), true);
			sound(player, ModSounds.SAW_HIT, 0.8f, 0.92f + player.getRandom().nextFloat() * 0.16f);
		}
	}

	private static void tickOverload(ServerPlayerEntity player, Runtime rt) {
		rt.overload++;
		if (rt.overload == GauntletConfig.OVERLOAD_BLAST_TICK) {
			double r = GauntletConfig.OVERLOAD_RADIUS;
			List<LivingEntity> hit = new ArrayList<>();
			for (LivingEntity target : targets(player, player.getBoundingBox().expand(r, 2, r))) {
				double distance = flatDistance(player.getPos(), target);
				if (distance <= r) {
					float falloff = (float) (1 - 0.35 * distance / r);
					Vec3d push = away(player.getPos(), target, flatLook(player)).multiply(GauntletConfig.OVERLOAD_KNOCKBACK * falloff).add(0, 0.48, 0);
					strike(player, target, GauntletConfig.OVERLOAD_DAMAGE * falloff, push, GauntletConfig.OVERLOAD_HITSTOP);
					hit.add(target);
				}
			}
			fx(player, Fx.OVERLOAD_BLAST, GauntletConfig.OVERLOAD_HITSTOP, centers(hit), true);
			sound(player, ModSounds.OVERLOAD_BLAST, 1.2f, 1f);
		} else if (rt.overload >= GauntletConfig.OVERLOAD_END_TICK) {
			retract(player, rt);
		}
	}

	/** 때리면 전개 시간이 조금 늘어난다. 처음 길이를 넘지는 않는다. */
	private static void gain(Runtime rt, int hits) {
		rt.hold = Math.min(GauntletConfig.HOLD_TICKS, rt.hold + GauntletConfig.HOLD_PER_HIT * Math.min(hits, 3));
		rt.dirty = true;
	}

	// ---- 판정 도구 -------------------------------------------------------

	public static boolean canHurt(PlayerEntity player, LivingEntity target) {
		if (target == player || !target.isAlive() || target.isSpectator() || target.isInvulnerable() || !target.isAttackable()
				|| target instanceof ArmorStandEntity || target.isConnectedThroughVehicle(player) || player.isTeammate(target)) {
			return false;
		}
		if (target instanceof PlayerEntity other) {
			return !other.isCreative() && player.shouldDamagePlayer(other);
		}
		if (target instanceof TameableEntity pet && pet.isOwner(player)) {
			return false;
		}
		// 광역 공격에 휘말리면 곤란한 우호 몹. 셜커처럼 골렘 계열이지만 적대적인 몹은 때릴 수 있다
		return !(target instanceof MerchantEntity) && !(target instanceof AllayEntity)
				&& !(target instanceof GolemEntity && !(target instanceof Monster));
	}

	private static List<LivingEntity> targets(ServerPlayerEntity player, Box box) {
		return new ArrayList<>(player.getWorld().getEntitiesByClass(LivingEntity.class, box, target -> canHurt(player, target) && player.canSee(target)));
	}

	/** 히트박스 옆면까지의 수평 거리. */
	private static double flatDistance(Vec3d from, LivingEntity target) {
		Box box = target.getBoundingBox();
		double dx = Math.max(0, Math.max(box.minX - from.x, from.x - box.maxX));
		double dz = Math.max(0, Math.max(box.minZ - from.z, from.z - box.maxZ));
		return Math.sqrt(dx * dx + dz * dz);
	}

	private static Vec3d flatLook(ServerPlayerEntity player) {
		return Vec3d.fromPolar(0, player.getYaw());
	}

	private static Vec3d away(Vec3d from, LivingEntity target, Vec3d fallback) {
		Vec3d d = new Vec3d(target.getX() - from.x, 0, target.getZ() - from.z);
		return d.lengthSquared() < 1.0e-4 ? fallback : d.normalize();
	}

	/** 한 대 때린다. 히트스톱 동안 대상을 붙잡아 두었다가 push 를 준다. */
	private static void strike(ServerPlayerEntity player, LivingEntity target, float damage, Vec3d push, int hitstop) {
		DamageSource source = new DamageSource(player.getWorld().getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(SAW_DAMAGE), player);
		Vec3d before = target.getVelocity();
		// 다단 판정이 무적 시간에 막히지 않게 한다
		target.timeUntilRegen = 0;
		if (!target.damage(source, damage)) {
			return;
		}
		player.onAttacking(target);
		double resistance = MathHelper.clamp(target.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE), 0, 1);
		if (resistance >= 1) {
			setMotion(target, before);
			return;
		}
		Vec3d after = push.multiply(1 - resistance);
		if (target instanceof PlayerEntity) {
			setMotion(target, after);
		} else {
			setMotion(target, Vec3d.ZERO);
			FROZEN.put(target, new Freeze(hitstop, after));
		}
	}

	private static void setMotion(LivingEntity target, Vec3d motion) {
		target.setVelocity(motion);
		target.velocityModified = true;
	}

	private static List<Vec3d> centers(List<LivingEntity> targets) {
		List<Vec3d> points = new ArrayList<>(targets.size());
		for (LivingEntity target : targets) {
			points.add(target.getPos().add(0, target.getHeight() * 0.55, 0));
		}
		return points;
	}

	private static void fx(ServerPlayerEntity player, Fx fx, float power, List<Vec3d> points, boolean toSelf) {
		ModPackets.sendFx(player, fx, player.getPos(), player.getYaw(), power, points, toSelf);
	}

	private static void sound(ServerPlayerEntity player, SoundEvent sound, float volume, float pitch) {
		player.getServerWorld().playSound(null, player.getX(), player.getY() + 1, player.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
	}

	private static void send(ServerPlayerEntity owner, ServerPlayerEntity onlyTo, Runtime rt) {
		ModPackets.sendState(owner, onlyTo, rt.phase, rt.hold, rt.dashCooldown, rt.cooldown);
	}
}
