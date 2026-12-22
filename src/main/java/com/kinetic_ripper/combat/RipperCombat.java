package com.kinetic_ripper.combat;

import com.kinetic_ripper.KineticRipperMod;
import com.kinetic_ripper.RipperConfig;
import com.kinetic_ripper.entity.GrappleHookEntity;
import com.kinetic_ripper.item.KineticRipperItem;
import com.kinetic_ripper.item.RipperState;
import com.kinetic_ripper.network.ModPackets;
import com.kinetic_ripper.network.ModPackets.Fx;
import com.kinetic_ripper.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.passive.AllayEntity;
import net.minecraft.entity.passive.GolemEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 서버 쪽 전투 판정 전부. 피해, 밀치기, RPM, 훅, 오버드라이브를 여기서 정한다. */
public final class RipperCombat {
	public static final RegistryKey<DamageType> SAW_DAMAGE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, KineticRipperMod.id("saw"));

	private static final Map<UUID, Runtime> RUNTIMES = new HashMap<>();
	private static final Map<LivingEntity, Freeze> FROZEN = new HashMap<>();

	private RipperCombat() {
	}

	/** 저장하지 않는 플레이어별 진행 상태. */
	private static final class Runtime {
		int cooldown;
		int hookCooldown;
		int overdrive;
		int dive;
		double diveSpeed;
		final Set<Integer> diveHit = new HashSet<>();
		Vec3d lastPos;
		double speed;
		boolean safeFall;
		int groundTicks;
		int shredHits;
		int shredTimer;
		List<LivingEntity> shredTargets = List.of();
		GrappleHookEntity hook;
		String lastSync = "";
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
		ServerTickEvents.END_SERVER_TICK.register(RipperCombat::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Runtime rt = RUNTIMES.remove(handler.player.getUuid());
			if (rt != null && rt.hook != null) {
				rt.hook.discard();
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			RUNTIMES.clear();
			FROZEN.clear();
		});
		EntityTrackingEvents.START_TRACKING.register((tracked, viewer) -> {
			if (tracked instanceof ServerPlayerEntity owner && KineticRipperItem.isHeld(owner)) {
				sendState(owner, viewer);
			}
		});
		// 훅으로 날아간 뒤 첫 착지는 낙하 피해가 없다
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (entity instanceof ServerPlayerEntity player && source.isIn(DamageTypeTags.IS_FALL)) {
				Runtime rt = RUNTIMES.get(player.getUuid());
				return rt == null || !rt.safeFall;
			}
			return true;
		});
	}

	private static Runtime runtime(ServerPlayerEntity player) {
		return RUNTIMES.computeIfAbsent(player.getUuid(), id -> new Runtime());
	}

	private static boolean usable(ServerPlayerEntity player) {
		return player.isAlive() && !player.isSpectator() && KineticRipperItem.isHeld(player);
	}

	public static boolean hasHook(ServerPlayerEntity player) {
		Runtime rt = RUNTIMES.get(player.getUuid());
		return rt != null && rt.hook != null && !rt.hook.isRemoved();
	}

	/** 오버드라이브나 훅 이동 중에는 RPM 이 식지 않는다. */
	public static boolean isBusy(ServerPlayerEntity player) {
		Runtime rt = RUNTIMES.get(player.getUuid());
		return rt != null && (rt.overdrive > 0 || rt.dive > 0 || hasHook(player));
	}

	// ---- 입력 -----------------------------------------------------------

	public static void comboAttack(ServerPlayerEntity player) {
		if (!usable(player)) {
			return;
		}
		Runtime rt = runtime(player);
		if (rt.overdrive > 0) {
			return;
		}
		if (hasHook(player)) {
			boolean latched = rt.hook.isLatched();
			dropHook(player, rt);
			if (latched) {
				startDive(player, rt);
				return;
			}
		}
		// 네트워크 지연으로 조금 일찍 도착한 입력은 버리지 않고 받아 준다
		if (rt.cooldown > 2) {
			return;
		}
		ItemStack stack = player.getMainHandStack();
		RipperState state = RipperState.read(stack);
		long now = player.getWorld().getTime();
		int combo = now - state.lastActive > RipperConfig.COMBO_RESET_TICKS || now < state.lastActive ? 0 : state.combo;
		rt.cooldown = RipperConfig.comboTicks(combo, state.rpm);
		state.combo = (combo + 1) % 3;
		state.lastActive = now;
		state.write(stack);

		Fx slash = combo == 0 ? Fx.SLASH_RIGHT : combo == 1 ? Fx.SLASH_LEFT : Fx.FINISHER;
		fx(player, slash, player.getPos(), state.rpm, List.of(), false);

		Vec3d look = flatLook(player);
		boolean finisher = combo == 2;
		List<LivingEntity> targets = finisher
				? around(player, player.getPos(), RipperConfig.FINISHER_RADIUS)
				: sweep(player, look);
		Vec3d focus = player.getPos().add(look.multiply(2.2));
		float damage = scaled(RipperConfig.COMBO_DAMAGE[combo], state.rpm) + speedBonus(rt);
		for (LivingEntity target : targets) {
			Vec3d push;
			if (finisher) {
				push = away(player.getPos(), target, look).multiply(RipperConfig.FINISHER_KNOCKBACK).add(0, 0.42, 0);
			} else if (combo == 0) {
				push = focus.subtract(target.getPos()).multiply(RipperConfig.PULL_STRENGTH, 0, RipperConfig.PULL_STRENGTH).add(0, 0.08, 0);
			} else {
				push = away(player.getPos(), target, look).multiply(0.12).add(0, 0.08, 0);
			}
			strike(player, target, damage, push, RipperConfig.HITSTOP_TICKS[combo]);
		}
		if (combo == 1) {
			rt.shredTargets = targets;
			rt.shredHits = RipperConfig.SHRED_HITS;
			rt.shredTimer = RipperConfig.SHRED_INTERVAL + 1;
		}
		float pitch = ModSounds.pitchFor(state.rpm);
		sound(player, finisher ? ModSounds.SAW_FINISHER : ModSounds.SAW_REV, finisher ? 1f : 0.7f, combo == 1 ? pitch * 1.08f : pitch);
		if (!targets.isEmpty()) {
			fx(player, Fx.HIT, player.getPos(), RipperConfig.HITSTOP_TICKS[combo], centers(targets), true);
			sound(player, ModSounds.SAW_GRIND, 0.9f, pitch);
		}
		addRpm(player, RipperConfig.RPM_PER_SWING + Math.min(RipperConfig.RPM_PER_HIT_CAP, RipperConfig.RPM_PER_HIT * targets.size()));
	}

	public static void startOverdrive(ServerPlayerEntity player) {
		if (!usable(player)) {
			return;
		}
		Runtime rt = runtime(player);
		ItemStack stack = player.getMainHandStack();
		RipperState state = RipperState.read(stack);
		if (rt.overdrive > 0 || state.rpm < RipperConfig.OVERDRIVE_MIN_RPM) {
			return;
		}
		rt.overdrive = RipperConfig.OVERDRIVE_TICKS;
		rt.shredHits = 0;
		state.combo = 0;
		state.lastActive = player.getWorld().getTime();
		state.write(stack);
		fx(player, Fx.OVERDRIVE_START, player.getPos(), state.rpm, List.of(), true);
		sound(player, ModSounds.SAW_OVERDRIVE, 1f, 1f);
	}

	public static void fireHook(ServerPlayerEntity player) {
		if (!usable(player)) {
			return;
		}
		Runtime rt = runtime(player);
		if (hasHook(player)) {
			releaseHook(player);
			return;
		}
		if (rt.hookCooldown > 0) {
			return;
		}
		GrappleHookEntity hook = new GrappleHookEntity(player, player.getRotationVec(1f));
		player.getServerWorld().spawnEntity(hook);
		rt.hook = hook;
		rt.dive = 0;
		RipperState state = RipperState.read(player.getMainHandStack());
		state.clearHook();
		state.hookActive = true;
		state.write(player.getMainHandStack());
		fx(player, Fx.HOOK_SHOOT, player.getPos(), 0, List.of(), false);
		sound(player, ModSounds.HOOK_SHOOT, 0.9f, 0.95f + player.getRandom().nextFloat() * 0.1f);
	}

	public static void releaseHook(ServerPlayerEntity player) {
		Runtime rt = runtime(player);
		if (hasHook(player)) {
			boolean latched = rt.hook.isLatched();
			dropHook(player, rt);
			if (latched) {
				rt.safeFall = true;
				rt.groundTicks = 0;
				fx(player, Fx.HOOK_RELEASE, player.getPos(), 0, List.of(), false);
			}
		}
	}

	private static void dropHook(ServerPlayerEntity player, Runtime rt) {
		if (rt.hook != null) {
			rt.hook.discard();
			rt.hook = null;
		}
		rt.hookCooldown = RipperConfig.HOOK_COOLDOWN;
		ItemStack stack = player.getMainHandStack();
		if (stack.getItem() instanceof KineticRipperItem) {
			RipperState state = RipperState.read(stack);
			state.clearHook();
			state.write(stack);
		}
	}

	// ---- 훅 엔티티가 부르는 것 -------------------------------------------

	public static void onHookLatched(ServerPlayerEntity player, GrappleHookEntity hook) {
		Runtime rt = runtime(player);
		if (rt.hook != hook) {
			hook.discard();
			return;
		}
		RipperState state = RipperState.read(player.getMainHandStack());
		state.hookActive = true;
		state.anchor = hook.getPos();
		Entity target = hook.getHookedEntity();
		state.anchorEntity = target == null ? null : target.getUuid();
		state.write(player.getMainHandStack());
		rt.safeFall = true;
		rt.groundTicks = 0;
		fx(player, Fx.HOOK_LATCH, hook.getPos(), 0, List.of(hook.getPos()), true);
		player.getServerWorld().playSound(null, hook.getX(), hook.getY(), hook.getZ(), ModSounds.HOOK_LATCH, SoundCategory.PLAYERS, 1.2f, 1f);
		addRpm(player, RipperConfig.RPM_PER_LATCH);
	}

	public static void onHookLost(ServerPlayerEntity player, GrappleHookEntity hook) {
		Runtime rt = runtime(player);
		if (rt.hook == hook) {
			releaseHook(player);
		} else {
			hook.discard();
		}
	}

	// ---- 다이브 컷 -------------------------------------------------------

	private static void startDive(ServerPlayerEntity player, Runtime rt) {
		rt.dive = RipperConfig.DIVE_MAX_TICKS;
		rt.diveSpeed = Math.max(rt.speed, RipperConfig.PULL_SPEED_START);
		rt.diveHit.clear();
		rt.safeFall = true;
		rt.groundTicks = 0;
		rt.cooldown = RipperConfig.COMBO_TICKS[0];
		fx(player, Fx.DIVE_START, player.getPos(), (float) rt.diveSpeed, List.of(), false);
		sound(player, ModSounds.SAW_REV, 1f, 1.4f);
	}

	private static void tickDive(ServerPlayerEntity player, Runtime rt) {
		int elapsed = RipperConfig.DIVE_MAX_TICKS - rt.dive;
		rt.dive--;
		rt.diveSpeed = Math.max(rt.diveSpeed, rt.speed);
		float rpm = RipperState.read(player.getMainHandStack()).rpm;
		List<LivingEntity> passed = new ArrayList<>();
		for (LivingEntity target : around(player, player.getPos(), RipperConfig.DIVE_PASS_RADIUS)) {
			if (rt.diveHit.add(target.getId())) {
				strike(player, target, scaled(RipperConfig.DIVE_PASS_DAMAGE, rpm) + speedBonus(rt), new Vec3d(0, 0.25, 0), 2);
				passed.add(target);
			}
		}
		if (!passed.isEmpty()) {
			fx(player, Fx.HIT, player.getPos(), 1, centers(passed), true);
			sound(player, ModSounds.SAW_GRIND, 0.9f, 1.2f);
		}
		// 땅에 닿거나, 벽에 막혀 멈추거나, 시간이 다 되면 그 자리에 충격파를 남긴다
		boolean stopped = elapsed > 3 && rt.speed < 0.12;
		if ((elapsed >= 1 && player.isOnGround()) || stopped || rt.dive <= 0) {
			rt.dive = 0;
			impact(player, rt, rpm);
		}
	}

	private static void impact(ServerPlayerEntity player, Runtime rt, float rpm) {
		float power = (float) MathHelper.clamp(rt.diveSpeed / RipperConfig.PULL_SPEED_MAX, 0.5, 1.2);
		List<LivingEntity> targets = around(player, player.getPos(), RipperConfig.DIVE_RADIUS);
		for (LivingEntity target : targets) {
			Vec3d push = away(player.getPos(), target, flatLook(player)).multiply(0.9 * power).add(0, 0.5 * power, 0);
			strike(player, target, scaled(RipperConfig.DIVE_DAMAGE, rpm) * power, push, 3);
		}
		fx(player, Fx.DIVE_IMPACT, player.getPos(), power, centers(targets), true);
		sound(player, ModSounds.SAW_FINISHER, 1.2f, 0.85f);
		addRpm(player, 8f + Math.min(RipperConfig.RPM_PER_HIT_CAP, RipperConfig.RPM_PER_HIT * targets.size()));
	}

	// ---- 틱 --------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		for (ServerPlayerEntity player : List.copyOf(server.getPlayerManager().getPlayerList())) {
			Runtime rt = RUNTIMES.get(player.getUuid());
			if (rt == null) {
				if (!KineticRipperItem.isHeld(player)) {
					continue;
				}
				rt = runtime(player);
			}
			tickPlayer(player, rt);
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
		Vec3d pos = player.getPos();
		double moved = rt.lastPos == null ? 0 : pos.distanceTo(rt.lastPos);
		// 순간이동은 속도로 치지 않는다. 패킷이 한 틱 비어도 급히 0 이 되지 않게 부드럽게 줄인다
		rt.speed = moved > 8 ? 0 : Math.max(moved, rt.speed * 0.7);
		rt.lastPos = pos;
		rt.cooldown = Math.max(0, rt.cooldown - 1);
		rt.hookCooldown = Math.max(0, rt.hookCooldown - 1);

		if (rt.hook != null && rt.hook.isRemoved()) {
			dropHook(player, rt);
		}
		if (!usable(player)) {
			rt.overdrive = 0;
			rt.dive = 0;
			rt.shredHits = 0;
			if (rt.hook != null) {
				dropHook(player, rt);
			}
		} else {
			if (rt.shredHits > 0 && --rt.shredTimer <= 0) {
				tickShred(player, rt);
			}
			if (rt.dive > 0) {
				tickDive(player, rt);
			}
			if (rt.overdrive > 0) {
				tickOverdrive(player, rt);
			}
		}
		if (hasHook(player) && rt.hook.isLatched()) {
			player.fallDistance = 0;
			rt.groundTicks = 0;
		} else if (rt.safeFall && player.isOnGround() && ++rt.groundTicks > 4) {
			rt.safeFall = false;
		}
		syncIfChanged(player, rt);
	}

	/** 2타 뒤에 따라붙는 톱날 틱 피해. */
	private static void tickShred(ServerPlayerEntity player, Runtime rt) {
		rt.shredHits--;
		rt.shredTimer = RipperConfig.SHRED_INTERVAL;
		float rpm = RipperState.read(player.getMainHandStack()).rpm;
		double reach = RipperConfig.COMBO_RADIUS + 1.5;
		List<LivingEntity> hit = new ArrayList<>();
		for (LivingEntity target : rt.shredTargets) {
			if (canHurt(player, target) && target.getWorld() == player.getWorld() && target.squaredDistanceTo(player) < reach * reach) {
				strike(player, target, scaled(RipperConfig.SHRED_DAMAGE, rpm), Vec3d.ZERO, 1);
				hit.add(target);
			}
		}
		if (!hit.isEmpty()) {
			fx(player, Fx.HIT, player.getPos(), 0, centers(hit), true);
		}
		if (rt.shredHits <= 0) {
			rt.shredTargets = List.of();
		}
	}

	private static void tickOverdrive(ServerPlayerEntity player, Runtime rt) {
		rt.overdrive--;
		ItemStack stack = player.getMainHandStack();
		RipperState state = RipperState.read(stack);
		state.rpm = Math.max(0f, state.rpm - RipperConfig.OVERDRIVE_COST / RipperConfig.OVERDRIVE_TICKS);
		state.lastActive = player.getWorld().getTime();
		state.write(stack);

		Vec3d focus = player.getPos().add(flatLook(player).multiply(1.8));
		List<LivingEntity> targets = around(player, player.getPos(), RipperConfig.OVERDRIVE_RADIUS);
		boolean bite = rt.overdrive % RipperConfig.OVERDRIVE_INTERVAL == 0;
		for (LivingEntity target : targets) {
			Vec3d pull = focus.subtract(target.getPos());
			pull = new Vec3d(pull.x, 0, pull.z).multiply(0.28).multiply(1 - resistance(target)).add(0, Math.min(0, target.getVelocity().y), 0);
			if (bite) {
				target.setOnFireFor(RipperConfig.OVERDRIVE_FIRE_SECONDS);
				strike(player, target, scaled(RipperConfig.OVERDRIVE_DAMAGE, RipperConfig.RPM_MAX), Vec3d.ZERO, 0);
			}
			setMotion(target, pull);
		}
		if (bite) {
			fx(player, Fx.OVERDRIVE_PULSE, player.getPos(), rt.overdrive, centers(targets), true);
			if (!targets.isEmpty()) {
				sound(player, ModSounds.SAW_GRIND, 0.6f, 1.35f);
			}
		}
		if (rt.overdrive == 0) {
			for (LivingEntity target : targets) {
				setMotion(target, away(player.getPos(), target, flatLook(player)).multiply(0.8 * (1 - resistance(target))).add(0, 0.35, 0));
			}
			fx(player, Fx.OVERDRIVE_END, player.getPos(), 1, List.of(), true);
			sound(player, ModSounds.STEAM_VENT, 0.7f, 1.2f);
		}
	}

	// ---- RPM / 열 --------------------------------------------------------

	private static void addRpm(ServerPlayerEntity player, float amount) {
		ItemStack stack = player.getMainHandStack();
		if (!(stack.getItem() instanceof KineticRipperItem)) {
			return;
		}
		RipperState state = RipperState.read(stack);
		state.rpm += amount;
		state.lastActive = player.getWorld().getTime();
		boolean vent = state.rpm >= RipperConfig.RPM_MAX;
		if (vent) {
			state.rpm = RipperConfig.VENT_RESET_RPM;
		}
		state.write(stack);
		if (vent) {
			vent(player);
		}
	}

	private static void vent(ServerPlayerEntity player) {
		for (LivingEntity target : around(player, player.getPos(), RipperConfig.VENT_RADIUS)) {
			Vec3d push = away(player.getPos(), target, flatLook(player)).multiply(RipperConfig.VENT_KNOCKBACK).add(0, 0.4, 0);
			strike(player, target, RipperConfig.VENT_DAMAGE, push, 0);
		}
		fx(player, Fx.VENT, player.getPos(), 1, List.of(), true);
		sound(player, ModSounds.STEAM_VENT, 1.1f, 1f);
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

	private static List<LivingEntity> around(ServerPlayerEntity player, Vec3d center, float radius) {
		Box box = new Box(center, center).expand(radius, 0, radius).stretch(0, player.getHeight(), 0).expand(0, RipperConfig.VERTICAL_REACH, 0);
		return new ArrayList<>(player.getWorld().getEntitiesByClass(LivingEntity.class, box, target ->
				canHurt(player, target) && flatDistance(center, target) <= radius && player.canSee(target)));
	}

	/** 앞쪽 호 안의 몹 + 바로 옆에 붙은 몹. */
	private static List<LivingEntity> sweep(ServerPlayerEntity player, Vec3d look) {
		double limit = Math.cos(Math.toRadians(RipperConfig.ARC_HALF_ANGLE));
		List<LivingEntity> targets = around(player, player.getPos(), RipperConfig.COMBO_RADIUS);
		targets.removeIf(target -> flatDistance(player.getPos(), target) > RipperConfig.NEAR_RADIUS
				&& away(player.getPos(), target, look).dotProduct(look) < limit);
		return targets;
	}

	/** 히트박스 옆면까지의 수평 거리. 덩치 큰 몹도 팔이 닿으면 맞는다. */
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

	private static float scaled(float damage, float rpm) {
		return damage * (1f + RipperConfig.RPM_DAMAGE_BONUS * rpm / RipperConfig.RPM_MAX);
	}

	private static float speedBonus(Runtime rt) {
		return (float) MathHelper.clamp((rt.speed - RipperConfig.SPEED_THRESHOLD) * RipperConfig.SPEED_DAMAGE, 0, RipperConfig.SPEED_DAMAGE_CAP);
	}

	private static double resistance(LivingEntity target) {
		return MathHelper.clamp(target.getAttributeValue(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE), 0, 1);
	}

	/** 한 대 때린다. 히트스톱 동안 대상을 붙잡아 두었다가 push 를 준다. */
	private static void strike(ServerPlayerEntity player, LivingEntity target, float damage, Vec3d push, int hitstop) {
		DamageSource source = new DamageSource(player.getWorld().getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(SAW_DAMAGE), player);
		Vec3d before = target.getVelocity();
		// 연속 절단이 무적 시간에 막히지 않게 한다
		target.timeUntilRegen = 0;
		if (!target.damage(source, damage)) {
			return;
		}
		player.onAttacking(target);
		double res = resistance(target);
		if (res >= 1) {
			setMotion(target, before);
			return;
		}
		Vec3d after = push.multiply(1 - res);
		if (hitstop <= 0 || target instanceof PlayerEntity) {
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

	// ---- 전송 ------------------------------------------------------------

	private static void fx(ServerPlayerEntity player, Fx fx, Vec3d pos, float power, List<Vec3d> points, boolean toSelf) {
		ModPackets.sendFx(player, fx, pos, player.getYaw(), power, points, toSelf);
	}

	private static void sound(ServerPlayerEntity player, SoundEvent sound, float volume, float pitch) {
		player.getServerWorld().playSound(null, player.getX(), player.getY() + 1, player.getZ(), sound, SoundCategory.PLAYERS, volume, pitch);
	}

	private static void syncIfChanged(ServerPlayerEntity player, Runtime rt) {
		RipperState state = RipperState.read(player.getMainHandStack());
		String key = KineticRipperItem.isHeld(player)
				? player.getId() + "|" + player.getWorld().getRegistryKey().getValue() + "|" + state.rpm + "|" + state.combo + "|" + hasHook(player) + "|" + (rt.hook == null ? -1 : rt.hook.getId()) + "|" + (rt.overdrive > 0)
				: "";
		if (!key.equals(rt.lastSync)) {
			rt.lastSync = key;
			sendState(player, null);
		}
	}

	private static void sendState(ServerPlayerEntity owner, ServerPlayerEntity onlyTo) {
		Runtime rt = runtime(owner);
		RipperState state = KineticRipperItem.isHeld(owner) ? RipperState.read(owner.getMainHandStack()) : new RipperState();
		ModPackets.sendState(owner, onlyTo, state.rpm, state.combo, hasHook(owner), rt.hook == null ? -1 : rt.hook.getId(), rt.overdrive);
	}
}
