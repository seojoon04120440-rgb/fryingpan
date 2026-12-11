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
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 서버 쪽 염력 상태 매니저.
 * V 키 입력 → 모드 A(원격 도구, 검+도구 동시 가능)/모드 B(포획·투척) 분기.
 */
public final class TelekinesisManager {
	private static final Map<UUID, PlayerSession> SESSIONS = new HashMap<>();
	/** 붙잡힌 대상 UUID → 시전자 UUID (중복 포획 방지). */
	private static final Map<UUID, UUID> HELD = new HashMap<>();
	/** 동시에 띄울 수 있는 도구 수 (검 1 + 그 외 도구 1). */
	private static final int MAX_TOOLS = 2;

	public static final class PlayerSession {
		final List<UUID> tools = new ArrayList<>(MAX_TOOLS);
		@Nullable GrabSession grab;
		boolean keyHeld;
		/** 원격 도구 사거리 (쉬프트+휠, -1 = 최대). */
		double toolReach = -1;
		int cooldownTicks;
	}

	private TelekinesisManager() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(TelekinesisManager::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> onDisconnect(handler.player));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			PlayerSession s = SESSIONS.get(newPlayer.getUuid());
			if (s != null && s.grab != null) endGrab(newPlayer, s, null);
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

	/** 차고 있는 코어의 성능 (안 차고 있으면 자수정 기준). */
	public static TelekinesisBalance.PowerStats statsOf(ServerPlayerEntity p) {
		CoreTier core = BraceletHelper.equippedCore(p);
		return TelekinesisBalance.stats(core == null ? CoreTier.AMETHYST : core);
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

		ItemStack main = p.getMainHandStack();
		ToolResonance res = ToolResonance.of(main);
		List<TelekineticToolEntity> out = findTools(p.getServer(), s);
		if (!out.isEmpty()) {
			// 검을 띄워 둔 채 곡괭이(또는 그 반대)를 들고 V → 둘 다 띄운다. 검은 왼쪽 호위로.
			if (out.size() < MAX_TOOLS && s.grab == null && res != ToolResonance.NONE && canPair(out.get(0), main)) {
				Unlocks.Check c = Unlocks.tool(res, core);
				if (!c.allowed()) {
					deny(p, s, c.reason());
					return;
				}
				launchTool(p, s, main);
				return;
			}
			// 그 외에는 띄운 도구를 전부 회수
			for (TelekineticToolEntity t : out) t.recall();
			return;
		}
		if (s.grab != null || s.cooldownTicks > 0) return;

		if (res != ToolResonance.NONE) {
			Unlocks.Check c = Unlocks.tool(res, core);
			if (!c.allowed()) {
				deny(p, s, c.reason());
				return;
			}
			launchTool(p, s, main);
			return;
		}
		if (main.getItem() instanceof ToolItem) {
			deny(p, s, Text.translatable("message.telekinesis.not_resonant_item", main.getName())
					.formatted(Formatting.GRAY));
			return;
		}
		startGrab(p, s, core);
	}

	/** 이미 떠 있는 도구와 손에 든 도구가 검 + 다른 도구 조합인지. */
	private static boolean canPair(TelekineticToolEntity out, ItemStack hand) {
		if (out.getState() == TelekineticToolEntity.STATE_RETURN) return false;
		return out.isSword() != (hand.getItem() instanceof SwordItem);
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
		TelekinesisBalance.PowerStats st = statsOf(p);
		double value;
		String key;
		if (s.grab != null) {
			s.grab.holdDistance = MathHelper.clamp(s.grab.holdDistance + dir * TelekinesisBalance.GRAB_DIST_STEP,
					TelekinesisBalance.GRAB_DIST_MIN, st.range());
			value = s.grab.holdDistance;
			key = "message.telekinesis.grab_distance";
		} else if (!findTools(p.getServer(), s).isEmpty()) {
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
	public static double toolReach(ServerPlayerEntity p, TelekinesisBalance.PowerStats st) {
		PlayerSession s = SESSIONS.get(p.getUuid());
		if (s == null || s.toolReach < 0) return st.range();
		return Math.min(s.toolReach, st.range());
	}

	private static void deny(ServerPlayerEntity p, PlayerSession s, Text reason) {
		PsyFx.deny(p, reason);
		s.cooldownTicks = TelekinesisBalance.DENY_COOLDOWN;
	}

	// ------------------------------------------------------------------ 모드 A

	private static void launchTool(ServerPlayerEntity p, PlayerSession s, ItemStack main) {
		TelekinesisBalance.PowerStats st = statsOf(p);
		ItemStack stack = main.copy();
		p.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);

		TelekineticToolEntity e = new TelekineticToolEntity(ModEntities.TELEKINETIC_TOOL, p.getWorld());
		Vec3d start = PsyFx.wristPos(p);
		e.setPosition(start.x, start.y - 0.25, start.z);
		e.setup(p, stack, st.tier());
		e.setVelocity(p.getRotationVec(1f).multiply(0.5 + st.flySpeed()));
		p.getWorld().spawnEntity(e);
		s.tools.add(e.getUuid());

		PsyFx.activate(p);
		PsyFx.sound(p.getServerWorld(), start, SoundEvents.ITEM_TRIDENT_THROW, 0.7f, 1.3f);
		s.cooldownTicks = TelekinesisBalance.ACTION_COOLDOWN;
	}

	/** 엔티티가 청크 재로드 등으로 다시 나타났을 때 세션에 다시 묶는다. */
	public static void bindTool(ServerPlayerEntity owner, TelekineticToolEntity tool) {
		PlayerSession s = session(owner);
		if (!s.tools.contains(tool.getUuid())) s.tools.add(tool.getUuid());
	}

	public static void unbindTool(UUID owner, TelekineticToolEntity tool) {
		PlayerSession s = SESSIONS.get(owner);
		if (s != null) s.tools.remove(tool.getUuid());
	}

	/**
	 * 이 검이 지금 왼쪽 호위 모드인지: 주인이 검 말고 다른 도구도 함께 띄워 두었으면 그렇다.
	 */
	public static boolean isEscort(ServerPlayerEntity owner, TelekineticToolEntity sword) {
		if (!sword.isSword()) return false;
		PlayerSession s = SESSIONS.get(owner.getUuid());
		if (s == null) return false;
		for (UUID id : s.tools) {
			if (id.equals(sword.getUuid())) continue;
			Entity e = owner.getServerWorld().getEntity(id);
			if (e instanceof TelekineticToolEntity t && t.isAlive() && !t.isSword()
					&& t.getState() != TelekineticToolEntity.STATE_RETURN) {
				return true;
			}
		}
		return false;
	}

	private static List<TelekineticToolEntity> findTools(MinecraftServer server, PlayerSession s) {
		List<TelekineticToolEntity> out = new ArrayList<>(s.tools.size());
		Iterator<UUID> it = s.tools.iterator();
		while (it.hasNext()) {
			UUID id = it.next();
			TelekineticToolEntity found = null;
			for (ServerWorld w : server.getWorlds()) {
				if (w.getEntity(id) instanceof TelekineticToolEntity t && t.isAlive()) {
					found = t;
					break;
				}
			}
			if (found == null) it.remove();
			else out.add(found);
		}
		return out;
	}

	// ------------------------------------------------------------------ 모드 B

	private static void startGrab(ServerPlayerEntity p, PlayerSession s, CoreTier core) {
		TelekinesisBalance.PowerStats st = TelekinesisBalance.stats(core);
		Entity target = Targeting.grabTarget(p, st.range());
		if (target == null) {
			p.sendMessage(Text.translatable("message.telekinesis.no_target").formatted(Formatting.DARK_GRAY), true);
			PsyFx.sound(p.getServerWorld(), PsyFx.wristPos(p), SoundEvents.BLOCK_AMETHYST_BLOCK_HIT, 0.5f, 1.8f);
			return;
		}
		GrabKind kind = Objects.requireNonNull(GrabKind.of(target));
		Unlocks.Check c = Unlocks.grab(kind, core);
		if (!c.allowed()) {
			deny(p, s, c.reason());
			return;
		}
		UUID holder = HELD.get(target.getUuid());
		if (holder != null && !holder.equals(p.getUuid())) {
			deny(p, s, Text.translatable("message.telekinesis.already_held").formatted(Formatting.GRAY));
			return;
		}

		double dist = p.getEyePos().distanceTo(target.getBoundingBox().getCenter());
		double hold = MathHelper.clamp(dist, 2.5, st.maxInitialHold());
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

	private static void tickGrab(ServerPlayerEntity p, PlayerSession s) {
		GrabSession g = s.grab;
		if (g == null) return;
		Entity t = g.target;
		TelekinesisBalance.PowerStats st = statsOf(p);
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
	}

	private static void throwHeld(ServerPlayerEntity p, PlayerSession s, boolean gentle) {
		GrabSession g = s.grab;
		if (g == null) return;
		TelekinesisBalance.PowerStats st = statsOf(p);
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
		s.cooldownTicks = TelekinesisBalance.ACTION_COOLDOWN;

		if (throwVel != null && t.isAlive() && !t.isRemoved()) {
			t.setVelocity(throwVel);
			t.velocityModified = true;
			ThrownTracker.add(t, p, g.kind, statsOf(p).throwPower());
			TkNetworking.sendLink(t, p, TkNetworking.LINK_THROWN);
			if (t.getWorld() instanceof ServerWorld w) {
				Vec3d c = t.getBoundingBox().getCenter();
				PsyFx.sparks(w, c, 12, 0.2, 0.2);
				PsyFx.sound(w, c, SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 0.9f, 1.4f);
				PsyFx.sound(w, c, SoundEvents.ITEM_TRIDENT_THROW, 0.8f, 0.7f + (float) throwVel.length() * 0.2f);
			}
		} else {
			TkNetworking.sendLink(t, p, TkNetworking.LINK_NONE);
		}
	}

	// ------------------------------------------------------------------ 틱

	private static void tick(MinecraftServer server) {
		for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
			PlayerSession s = SESSIONS.get(p.getUuid());
			if (s == null) continue;
			if (s.grab != null) tickGrab(p, s);
			if (s.cooldownTicks > 0) s.cooldownTicks--;
		}
		ThrownTracker.tick(server);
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
		// 저장되기 전에 인벤토리로 돌려준다
		for (TelekineticToolEntity tool : findTools(p.getServer(), s)) tool.giveBackTo(p);
	}
}
