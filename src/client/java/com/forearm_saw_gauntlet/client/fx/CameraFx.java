package com.forearm_saw_gauntlet.client.fx;

import com.forearm_saw_gauntlet.client.ClientGauntletState;
import com.forearm_saw_gauntlet.client.render.ArmPose.Anim;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** 내 화면의 흔들림, 킥, 시야각 펀치. */
public final class CameraFx {
	private static float shake, lastShake;
	private static float kick, lastKick;
	private static float roll, lastRoll;
	private static float fov = 1f, lastFov = 1f;
	private static float punch;

	private CameraFx() {
	}

	public static void shake(float strength) {
		shake = Math.min(1.8f, Math.max(shake, strength));
	}

	/** @param pitch 위로 튀는 각도 @param side 기우는 각도 */
	public static void kick(float pitch, float side) {
		kick += pitch;
		roll += side;
	}

	/** 시야각을 순간적으로 넓힌다 (0.1 = 10%). */
	public static void punch(float amount) {
		punch = Math.max(punch, amount);
	}

	public static void tick(PlayerEntity player) {
		lastShake = shake;
		lastKick = kick;
		lastRoll = roll;
		lastFov = fov;
		shake = shake < 0.02f ? 0f : shake * 0.68f;
		kick = Math.abs(kick) < 0.02f ? 0f : kick * 0.6f;
		roll = Math.abs(roll) < 0.02f ? 0f : roll * 0.62f;
		punch = punch < 0.003f ? 0f : punch * 0.7f;
		// 과부하: 팔을 모으는 동안 당겨지고, 터지면서 풀린다
		ClientGauntletState state = ClientGauntletState.of(player);
		float zoom = 0f;
		if (state.anim() == Anim.OVERLOAD) {
			float p = state.progress();
			zoom = p < 0.32f ? MathHelper.clamp(p / 0.26f, 0f, 1f) * 0.2f : 0f;
		}
		float target = 1f - zoom + punch;
		fov = MathHelper.lerp(target > fov ? 0.75f : 0.5f, fov, target);
		if (Math.abs(fov - 1f) < 0.002f && target == 1f) {
			fov = 1f;
		}
	}

	public static void reset() {
		shake = lastShake = kick = lastKick = roll = lastRoll = punch = 0f;
		fov = lastFov = 1f;
	}

	public static float fov(float tickDelta) {
		return MathHelper.lerp(tickDelta, lastFov, fov);
	}

	public static void tilt(MatrixStack matrices, float tickDelta) {
		float s = MathHelper.lerp(tickDelta, lastShake, shake), k = MathHelper.lerp(tickDelta, lastKick, kick), r = MathHelper.lerp(tickDelta, lastRoll, roll);
		if (s < 0.01f && Math.abs(k) < 0.01f && Math.abs(r) < 0.01f) {
			return;
		}
		// 멀미 옵션(왜곡 효과)을 낮춘 사람에게는 그만큼 약하게
		float strength = MinecraftClient.getInstance().options.getDistortionEffectScale().getValue().floatValue();
		float t = ClientGauntletState.now();
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((-k + MathHelper.sin(t * 4.9f + 1f) * s * 0.9f) * strength));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((r + MathHelper.sin(t * 3.7f) * s * 1.4f) * strength));
	}
}
