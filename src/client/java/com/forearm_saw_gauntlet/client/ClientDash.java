package com.forearm_saw_gauntlet.client;

import com.forearm_saw_gauntlet.GauntletConfig;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** 내 캐릭터의 돌진 움직임. 지연 없이 부드럽도록 내 클라이언트가 계산하고, 피해 판정은 서버가 한다. */
public final class ClientDash {
	private static Vec3d direction = Vec3d.ZERO;
	private static int ticks;
	private static int frozen;
	private static boolean stopped;

	private ClientDash() {
	}

	public static void start(ClientPlayerEntity player) {
		// 위아래는 조금만 따라간다. 바닥을 보고 써도 앞으로 나간다
		direction = Vec3d.fromPolar(MathHelper.clamp(player.getPitch(), -28f, 12f), player.getYaw());
		ticks = GauntletConfig.DASH_TICKS;
		frozen = 0;
		stopped = false;
		push(player, 1f);
	}

	/** 처음 맞힌 순간 몸도 함께 멈칫한다. 돌진 한 번에 한 번만. */
	public static void hitstop(int length) {
		if (ticks > 0 && !stopped) {
			frozen = length;
			stopped = true;
		}
	}

	public static void cancel() {
		ticks = 0;
		frozen = 0;
	}

	public static void tick(ClientPlayerEntity player) {
		if (frozen > 0) {
			frozen--;
			player.setVelocity(direction.multiply(0.04));
			return;
		}
		if (ticks <= 0) {
			return;
		}
		ticks--;
		if (ticks == 0 || player.horizontalCollision) {
			ticks = 0;
			player.setVelocity(player.getVelocity().multiply(0.45, 1, 0.45));
			return;
		}
		push(player, ticks / (float) GauntletConfig.DASH_TICKS);
	}

	private static void push(ClientPlayerEntity player, float left) {
		double speed = GauntletConfig.DASH_SPEED * (0.75 + 0.25 * left);
		player.setVelocity(direction.x * speed, direction.y * speed + 0.05, direction.z * speed);
		player.fallDistance = 0;
	}
}
