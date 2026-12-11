package kr.telekinesis.power;

import kr.telekinesis.entity.TelekineticToolEntity;
import kr.telekinesis.mixin.ServerPlayNetworkHandlerAccessor;
import kr.telekinesis.network.TkNetworking;
import kr.telekinesis.registry.ModEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ToolItem;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 서버 쪽 염력 상태 매니저.
 * V 키 입력 → 모드 A(원격 도구)/모드 B(포획·투척) 분기, 과부하·쿨타임·숙련도 동기화.
 */
public final class TelekinesisManager {
	private static final Map<UUID, PlayerSession> SESSIONS = new HashMap<>();
	/** 붙잡힌 대상 UUID → 시전자 UUID (중복 포획 방지). */
	private static final Map<UUID, UUID> HELD = new HashMap<>();

	public static final class PlayerSession {
		@Nullable UUID toolUuid;
		@Nullable GrabSession grab;
		boolean keyHeld;
		/** 원격 도구 사거리 (쉬프트+휠, -1 = 최대). */
		double toolReach = -1;
		int syncTimer;
		long lastSyncKey = Long.MIN_VALUE;
	}

	private TelekinesisManager() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(TelekinesisManager::tick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> forceSync(handler.player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> onDisconnect(handler.player));
		ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) ->
				MasteryData.of(newPlayer).copyFrom(MasteryData.of(oldPlayer)));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			PlayerSession s = SESSIONS.get(newPlayer.getUuid());
			if (s != null && s.grab != null) endGrab(newPlayer, s, null);
			forceSync(newPlayer);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SESSIONS.clear();
			HELD.clear();
			ThrownTracker.clear();
		});
	}

	private static PlayerSession session(ServerPlayerEntity p) {
		return SESSIONS.computeIfAbsent(p.getUuid(), k -> new PlayerSession());
	}

	// ------------------------------------------------------------------ 입력

	public static void onKeyPressed(ServerPlayerEntity p) {
		PlayerSession s = session(p);
		s.keyHeld = true;
		if (!p.isAlive() || p.isSpectator()) return;

		CoreTier core = BraceletHelper.equippedCore(p);
		if (core == null) {
			p.sendMessage(Text.translatable("message.telekinesis.no_bracelet").formatted(Formatting.GRAY), true);
			return;
		}
		MasteryData d = MasteryData.of(p);

		// 날아가 있는 도구가 있으면 무조건 회수
		TelekineticToolEntity tool = findTool(p.getServer(), s);
		if (tool != null) {
			tool.recall();
			return;
		}
		if (s.grab != null) return;

		if (d.overloadTicks > 0) {
			PsyFx.deny(p, Text.translatable("message.telekinesis.overloaded",
					String.format("%.1f", d.overloadTicks / 20f)).formatted(Formatting.RED));
			return;
		}
		if (d.cooldownTicks > 0) return;

		ItemStack main = p.getMainHandStack();
		ToolResonance res = ToolResonance.of(main);
		if (res != ToolResonance.NONE) {
			Unlocks.Check c = Unlocks.tool(res, core, d.level());
			if (!c.allowed()) {
				deny(p, d, c.reason());
				return;
			}
			launchTool(p, s, d, main);
			return;
		}
		if (main.getItem() instanceof ToolItem) {
			deny(p, d, Text.translatable("message.telekinesis.not_resonant_item", main.getName())
					.formatted(Formatting.GRAY));
			return;
		}
		startGrab(p, s, d, core);
	}

	public static void onKeyReleased(ServerPlayerEntity p, boolean sneaking) {
		PlayerSession s = session(p);
		s.keyHeld = false;
		if (s.grab == null) return;
		throwHeld(p, s, sneaking);
	}

	/** 쉬프트 + 휠: 붙잡은 대상과의 거리 / 원격 도구 사거리 조절. dir = +1 멀리, -1 가까이 */
	public static void onScroll(ServerPlayerEntity p, int dir) {
		PlayerSession s = session(p);
		MasteryData d = MasteryData.of(p);
		TelekinesisBalance.LevelStats st = d.stats();
		double value;
		String key;
		if (s.grab != null) {
			s.grab.holdDistance = MathHelper.clamp(s.grab.holdDistance + dir * TelekinesisBalance.GRAB_DIST_STEP,
					TelekinesisBalance.GRAB_DIST_MIN, st.range());
			value = s.grab.holdDistance;
			key = "message.telekinesis.grab_distance";
		} else if (findTool(p.getServer(), s) != null) {
			s.toolReach = MathHelper.clamp(toolReach(p, st) + dir * TelekinesisBalance.TOOL_REACH_STEP,
					TelekinesisBalance.TOOL_REACH_MIN, st.range());
			value = s.toolReach;
			key = "message.telekinesis.tool_reach";
		} else {
			return;
		}
		p.sendMessage(Text.translatable(key, String.format("%.1f", value), (int) st.range())
				.formatted(Formatting.LIGHT_PURPLE), true);
		float pitch = (float) (0.6 + 1.2 * (1.0 - value / st.range()));
		PsyFx.sound(p.getServerWorld(), PsyFx.wristPos(p), SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, 0.5f, pitch);
	}

	/** 원격 도구가 블록/적을 찾는 거리. */
	public static double toolReach(ServerPlayerEntity p, TelekinesisBalance.LevelStats st) {
		PlayerSession s = SESSIONS.get(p.getUuid());
		if (s == null || s.toolReach < 0) return st.range();
		return Math.min(s.toolReach, st.range());
	}

	private static void deny(ServerPlayerEntity p, MasteryData d, Text reason) {
		PsyFx.deny(p, reason);
		d.cooldownTicks = TelekinesisBalance.DENY_COOLDOWN;
	}

	// ------------------------------------------------------------------ 모드 A

	private static void launchTool(ServerPlayerEntity p, PlayerSession s, MasteryData d, ItemStack main) {
		ItemStack stack = main.copy();
		p.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);

		TelekineticToolEntity e = new TelekineticToolEntity(ModEntities.TELEKINETIC_TOOL, p.getWorld());
		Vec3d start = PsyFx.wristPos(p);
		e.setPosition(start.x, start.y - 0.25, start.z);
		e.setup(p, stack, d.level());
		e.setVelocity(p.getRotationVec(1f).multiply(0.5 + d.stats().flySpeed()));
		p.getWorld().spawnEntity(e);
		s.toolUuid = e.getUuid();

		PsyFx.activate(p);
		PsyFx.sound(p.getServerWorld(), start, SoundEvents.ITEM_TRIDENT_THROW, 0.7f, 1.3f);
		d.cooldownTicks = TelekinesisBalance.ACTION_COOLDOWN;
	}

	/** 엔티티가 청크 재로드 등으로 다시 나타났을 때 세션에 다시 묶는다. */
	public static void bindTool(ServerPlayerEntity owner, TelekineticToolEntity tool) {
		PlayerSession s = session(owner);
		if (!tool.getUuid().equals(s.toolUuid)) s.toolUuid = tool.getUuid();
	}

	public static void unbindTool(UUID owner, TelekineticToolEntity tool) {
		PlayerSession s = SESSIONS.get(owner);
		if (s != null && tool.getUuid().equals(s.toolUuid)) s.toolUuid = null;
	}

	@Nullable
	private static TelekineticToolEntity findTool(MinecraftServer server, PlayerSession s) {
		if (s.toolUuid == null) return null;
		for (ServerWorld w : server.getWorlds()) {
			Entity e = w.getEntity(s.toolUuid);
			if (e instanceof TelekineticToolEntity t && t.isAlive()) return t;
		}
		s.toolUuid = null;
		return null;
	}

	// ------------------------------------------------------------------ 모드 B

	private static void startGrab(ServerPlayerEntity p, PlayerSession s, MasteryData d, CoreTier core) {
		TelekinesisBalance.LevelStats st = d.stats();
		Entity target = Targeting.grabTarget(p, st.range());
		if (target == null) {
			p.sendMessage(Text.translatable("message.telekinesis.no_target").formatted(Formatting.DARK_GRAY), true);
			PsyFx.sound(p.getServerWorld(), PsyFx.wristPos(p), SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, 0.5f, 1.8f);
			return;
		}
		GrabKind kind = Objects.requireNonNull(GrabKind.of(target));
		Unlocks.Check c = Unlocks.grab(kind, core, d.level());
		if (!c.allowed()) {
			deny(p, d, c.reason());
			return;
		}
		UUID holder = HELD.get(target.getUuid());
		if (holder != null && !holder.equals(p.getUuid())) {
			deny(p, d, Text.translatable("message.telekinesis.already_held").formatted(Formatting.GRAY));
			return;
		}

		double dist = p.getEyePos().distanceTo(target.getBoundingBox().getCenter());
		double hold = MathHelper.clamp(dist, 2.5, 3.0 + d.level() * 1.2);
		GrabSession g = new GrabSession(target, kind, hold);
		s.grab = g;
		HELD.put(target.getUuid(), p.getUuid());
		if (kind != GrabKind.PLAYER) target.setNoGravity(true);

		PsyFx.activate(p);
		ServerWorld w = p.getServerWorld();
		Vec3d c0 = target.getBoundingBox().getCenter();
		PsyFx.sparks(w, c0, 16, target.getWidth() * 0.5, 0.08);
		PsyFx.sound(w, c0, SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.6f, 1.7f);
		if (target instanceof ServerPlayerEntity victim) {
			victim.sendMessage(Text.translatable("message.telekinesis.you_are_held", p.getDisplayName())
					.formatted(Formatting.LIGHT_PURPLE), true);
		}
		TkNetworking.sendLink(target, p, TkNetworking.LINK_HELD);
	}

	private static void tickGrab(ServerPlayerEntity p, PlayerSession s, MasteryData d) {
		GrabSession g = s.grab;
		if (g == null) return;
		Entity t = g.target;
		TelekinesisBalance.LevelStats st = d.stats();
		g.ticks++;

		boolean lost = !t.isAlive() || t.isRemoved() || t.getWorld() != p.getWorld() || !p.isAlive()
				|| t.squaredDistanceTo(p) > MathHelper.square(st.range() + 6)
				|| BraceletHelper.equippedCore(p) == null;
		// 키 해제 패킷을 놓쳤을 때를 대비한 안전장치 (클라이언트가 계속 눌렀다고 알리지 않는다면 놓음)
		if (lost || !s.keyHeld) {
			if (lost) endGrab(p, s, null);
			else throwHeld(p, s, false);
			return;
		}

		Vec3d eye = p.getEyePos();
		Vec3d look = p.getRotationVec(1f);
		Vec3d anchor = eye.add(look.multiply(g.holdDistance));
		// 벽 안으로 끌고 들어가지 않게
		BlockHitResult wall = p.getWorld().raycast(new RaycastContext(eye, anchor,
				RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
		if (wall.getType() == HitResult.Type.BLOCK) {
			anchor = wall.getPos().subtract(look.multiply(0.5 + t.getWidth() * 0.5));
		}
		// Lv.1 떨림
		if (st.tremble() > 0) {
			var r = p.getRandom();
			double k = st.tremble() * 1.6;
			anchor = anchor.add(r.nextGaussian() * k, r.nextGaussian() * k, r.nextGaussian() * k);
		}
		g.pushAnchor(anchor);

		Vec3d center = t.getBoundingBox().getCenter();
		Vec3d delta = anchor.subtract(center);
		double weight = 1.0 / Math.sqrt(g.heaviness);
		double maxSpeed = (0.5 + st.flySpeed() * 1.4) * weight;
		// 멀리 당기거나 밀어도 따라올 수 있게 거리 차이에 비례해 가속
		maxSpeed *= 1.0 + Math.min(2.0, delta.length() * 0.15);
		Vec3d desired = delta.multiply(st.grabPull() * weight);
		if (desired.length() > maxSpeed) desired = desired.normalize().multiply(maxSpeed);
		Vec3d v = t.getVelocity().multiply(0.3).add(desired.multiply(0.7));
		t.setVelocity(v);
		t.velocityModified = true;
		t.fallDistance = 0;

		if (t instanceof MobEntity mob) mob.getNavigation().stop();
		if (t instanceof ItemEntity item) item.setPickupDelay(10);
		if (t instanceof ServerPlayerEntity sp) {
			((ServerPlayNetworkHandlerAccessor) sp.networkHandler).telekinesis$setFloatingTicks(0);
		}

		d.strain += (float) (g.kind.strainCost * (1.0 + (g.heaviness - 1.0) * 0.25));
	}

	private static void throwHeld(ServerPlayerEntity p, PlayerSession s, boolean gentle) {
		GrabSession g = s.grab;
		if (g == null) return;
		MasteryData d = MasteryData.of(p);
		TelekinesisBalance.LevelStats st = d.stats();
		Vec3d inertia = g.anchorVelocity();
		Vec3d look = p.getRotationVec(1f);
		double weight = 1.0 / Math.sqrt(g.heaviness);

		Vec3d vel;
		if (gentle) {
			vel = inertia.multiply(0.5); // 웅크리고 떼면 살며시 내려놓기
		} else {
			vel = look.multiply(st.throwPower() * 0.55).add(inertia.multiply(st.inertiaGain()));
			vel = vel.add(0, 0.08, 0);
		}
		vel = vel.multiply(weight);
		double max = st.maxThrowSpeed();
		if (vel.length() > max) vel = vel.normalize().multiply(max);

		endGrab(p, s, gentle ? null : vel);
		if (gentle) {
			g.target.setVelocity(vel);
			g.target.velocityModified = true;
		}
	}

	/** @param throwVel null 이면 그냥 놓음 */
	private static void endGrab(ServerPlayerEntity p, PlayerSession s, @Nullable Vec3d throwVel) {
		GrabSession g = s.grab;
		s.grab = null;
		if (g == null) return;
		Entity t = g.target;
		HELD.remove(t.getUuid());
		if (g.kind != GrabKind.PLAYER) t.setNoGravity(g.hadNoGravity);
		MasteryData d = MasteryData.of(p);
		d.cooldownTicks = TelekinesisBalance.ACTION_COOLDOWN;

		if (throwVel != null && t.isAlive() && !t.isRemoved()) {
			t.setVelocity(throwVel);
			t.velocityModified = true;
			ThrownTracker.add(t, p, g.kind, d.stats().throwPower());
			TkNetworking.sendLink(t, p, TkNetworking.LINK_THROWN);
			if (t.getWorld() instanceof ServerWorld w) {
				Vec3d c = t.getBoundingBox().getCenter();
				PsyFx.sparks(w, c, 12, 0.2, 0.2);
				PsyFx.sound(w, c, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9f, 1.4f);
				PsyFx.sound(w, c, SoundEvents.ITEM_TRIDENT_THROW, 0.8f, 0.7f + (float) throwVel.length() * 0.2f);
			}
			grantXp(p, TelekinesisBalance.XP_THROW);
		} else {
			TkNetworking.sendLink(t, p, TkNetworking.LINK_NONE);
		}
	}

	// ------------------------------------------------------------------ 틱

	private static void tick(MinecraftServer server) {
		for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
			PlayerSession s = session(p);
			MasteryData d = MasteryData.of(p);
			TelekinesisBalance.LevelStats st = d.stats();

			if (s.grab != null) tickGrab(p, s, d);
			TelekineticToolEntity tool = s.toolUuid != null ? findTool(server, s) : null;
			if (tool != null) d.strain += tool.isMining() ? 1.25f : 1.0f;

			boolean active = s.grab != null || tool != null;
			if (!active) {
				d.strain = Math.max(0f, d.strain - (TelekinesisBalance.STRAIN_RECOVERY_BASE + d.level()));
			}
			if (active && !st.unlimitedStrain() && d.strain >= st.maxStrain()) {
				overload(p, s, d, tool);
			}
			if (st.unlimitedStrain()) d.strain = 0f;

			if (d.overloadTicks > 0) d.overloadTicks--;
			if (d.cooldownTicks > 0) d.cooldownTicks--;

			sync(p, s, d);
		}
		ThrownTracker.tick(server);
	}

	private static void overload(ServerPlayerEntity p, PlayerSession s, MasteryData d, @Nullable TelekineticToolEntity tool) {
		TelekinesisBalance.LevelStats st = d.stats();
		d.overloadTicks = st.overloadTicks();
		if (s.grab != null) endGrab(p, s, null);
		if (tool != null) tool.recall();
		PsyFx.overload(p);
		p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1, false, false, true));
		p.sendMessage(Text.translatable("message.telekinesis.overload",
				String.format("%.1f", st.overloadTicks() / 20f)).formatted(Formatting.RED, Formatting.BOLD), true);
	}

	// ------------------------------------------------------------------ 숙련도

	public static void grantXp(ServerPlayerEntity p, int amount) {
		MasteryData d = MasteryData.of(p);
		int newLevel = d.addXp(amount);
		if (newLevel > 0) {
			ServerWorld w = p.getServerWorld();
			Vec3d c = p.getPos().add(0, 1, 0);
			PsyFx.sparks(w, c, 60, 0.6, 0.25);
			PsyFx.dust(w, c, 30, 0.7);
			PsyFx.sound(w, c, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1.2f);
			PsyFx.sound(w, c, SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 1.0f, 0.7f);
			p.sendMessage(Text.translatable("message.telekinesis.level_up", newLevel)
					.formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD), false);
			p.sendMessage(Text.translatable("message.telekinesis.level_up." + newLevel)
					.formatted(Formatting.GRAY), false);
			forceSync(p);
		}
	}

	public static void forceSync(ServerPlayerEntity p) {
		PlayerSession s = session(p);
		s.lastSyncKey = Long.MIN_VALUE;
		s.syncTimer = 0;
	}

	private static void sync(ServerPlayerEntity p, PlayerSession s, MasteryData d) {
		if (--s.syncTimer > 0) return;
		CoreTier core = BraceletHelper.equippedCore(p);
		long key = d.xp() * 1_000_003L
				+ (long) Math.round(d.strain) * 7919L
				+ d.overloadTicks / 2 * 31L
				+ (core == null ? -1 : core.ordinal());
		if (key != s.lastSyncKey) {
			s.lastSyncKey = key;
			TkNetworking.sendMastery(p, d, core);
		}
		s.syncTimer = 2;
	}

	// ------------------------------------------------------------------ 접속 종료

	private static void onDisconnect(ServerPlayerEntity p) {
		PlayerSession s = SESSIONS.remove(p.getUuid());
		if (s == null) return;
		if (s.grab != null) {
			GrabSession g = s.grab;
			s.grab = null;
			HELD.remove(g.target.getUuid());
			if (g.kind != GrabKind.PLAYER) g.target.setNoGravity(g.hadNoGravity);
		}
		HELD.values().removeIf(owner -> owner.equals(p.getUuid()));
		TelekineticToolEntity tool = findTool(p.getServer(), s);
		if (tool != null) tool.giveBackTo(p); // 저장되기 전에 인벤토리로 돌려준다
	}
}
