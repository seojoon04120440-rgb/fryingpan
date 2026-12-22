package com.kinetic_ripper.client;

import com.kinetic_ripper.RipperConfig;
import com.kinetic_ripper.client.fx.RipperFx;
import com.kinetic_ripper.entity.GrappleHookEntity;
import com.kinetic_ripper.network.ModPackets;
import com.kinetic_ripper.network.ModPackets.Fx;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/** 내 캐릭터가 줄에 끌려가는 움직임. 지연 없이 부드럽도록 내 클라이언트가 계산한다. */
public final class ClientGrapple {
	/** 이미 놓은 훅. 서버의 동기화가 도착할 때까지 다시 끌려가지 않게 기억한다. */
	private static int releasedHook = -1;
	private static int pullTicks;
	private static int stuckTicks;
	private static boolean sneakHeld;
	private static Vec3d lastPos = Vec3d.ZERO;

	private ClientGrapple() {
	}

	/** 지금 살아 있는 내 훅. */
	@Nullable
	public static GrappleHookEntity current(ClientPlayerEntity player) {
		ClientRipperState state = ClientRipperState.of(player);
		if (!state.hookActive || state.hookId == releasedHook) {
			return null;
		}
		return player.getWorld().getEntityById(state.hookId) instanceof GrappleHookEntity hook && !hook.isRemoved() ? hook : null;
	}

	/** 우클릭: 사출, 이미 나가 있으면 해제. */
	public static void toggle() {
		ClientPlayerEntity player = MinecraftClient.getInstance().player;
		if (player == null || player.isSpectator()) {
			return;
		}
		GrappleHookEntity hook = current(player);
		if (hook != null) {
			release(player, hook, true);
			return;
		}
		sneakHeld = true;
		ClientPlayNetworking.send(ModPackets.HOOK_FIRE, PacketByteBufs.empty());
		playFx(player, Fx.HOOK_SHOOT);
	}

	private static void playFx(ClientPlayerEntity player, Fx fx) {
		RipperFx.play(fx, player.getId(), player.getPos(), player.getYaw(), 0, List.of());
	}

	public static void tick(ClientPlayerEntity player) {
		boolean sneak = player.input != null && player.input.sneaking;
		boolean sneakPressed = sneak && !sneakHeld;
		sneakHeld = sneak;
		GrappleHookEntity hook = current(player);
		if (hook == null || !hook.isLatched()) {
			if (hook != null && sneakPressed) {
				release(player, hook, false);
			}
			pullTicks = 0;
			stuckTicks = 0;
			lastPos = player.getPos();
			return;
		}
		if (sneakPressed) {
			release(player, hook, true);
			return;
		}
		pull(player, hook);
	}

	private static void pull(ClientPlayerEntity player, GrappleHookEntity hook) {
		Vec3d chest = player.getPos().add(0, player.getHeight() * 0.6, 0);
		Vec3d line = hook.getPos().subtract(chest);
		double distance = line.length();
		pullTicks++;
		stuckTicks = player.getPos().squaredDistanceTo(lastPos) < 0.004 ? stuckTicks + 1 : 0;
		lastPos = player.getPos();
		if (distance < (hook.isHookedToEntity() ? 2.4 : 1.7) || (pullTicks > 6 && stuckTicks > 6)) {
			release(player, hook, true);
			return;
		}
		double speed = Math.min(RipperConfig.PULL_SPEED_MAX, RipperConfig.PULL_SPEED_START + pullTicks * RipperConfig.PULL_ACCEL);
		// 도착 직전에 지나치지 않도록 남은 거리보다 빠르게는 가지 않는다
		Vec3d wanted = line.normalize().multiply(Math.min(speed, distance));
		Vec3d velocity = player.getVelocity().lerp(wanted, 0.42);
		if (player.horizontalCollision && line.y > 0.4) {
			velocity = new Vec3d(velocity.x, Math.max(velocity.y, 0.55), velocity.z);
		}
		player.setVelocity(velocity);
		player.fallDistance = 0;
	}

	/** @param boost 관성 점프를 줄지 */
	private static void release(ClientPlayerEntity player, GrappleHookEntity hook, boolean boost) {
		boolean latched = hook.isLatched();
		letGo(hook);
		ClientPlayNetworking.send(ModPackets.HOOK_RELEASE, PacketByteBufs.empty());
		if (latched && boost) {
			Vec3d look = Vec3d.fromPolar(0, player.getYaw());
			Vec3d v = player.getVelocity().multiply(1.08, 1, 1.08).add(look.multiply(RipperConfig.RELEASE_FORWARD));
			v = new Vec3d(v.x, Math.max(v.y * 0.6 + 0.2, RipperConfig.RELEASE_LIFT), v.z);
			double speed = v.length();
			player.setVelocity(speed > RipperConfig.RELEASE_SPEED_CAP ? v.multiply(RipperConfig.RELEASE_SPEED_CAP / speed) : v);
			playFx(player, Fx.HOOK_RELEASE);
		}
	}

	/** 다이브 컷: 속도를 그대로 두고 아래로 꽂는다. */
	public static void dive(ClientPlayerEntity player, GrappleHookEntity hook) {
		letGo(hook);
		Vec3d v = player.getVelocity();
		player.setVelocity(v.x * 1.05, Math.min(v.y, 0.1) - 0.35, v.z * 1.05);
	}

	private static void letGo(GrappleHookEntity hook) {
		releasedHook = hook.getId();
		pullTicks = 0;
		stuckTicks = 0;
	}

	public static void reset() {
		releasedHook = -1;
		pullTicks = 0;
		stuckTicks = 0;
	}
}
