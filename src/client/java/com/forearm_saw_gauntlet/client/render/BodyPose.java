package com.forearm_saw_gauntlet.client.render;

import com.forearm_saw_gauntlet.client.ClientGauntletState;
import com.forearm_saw_gauntlet.client.render.ArmPose.Anim;
import com.forearm_saw_gauntlet.item.ForearmSawGauntletItem;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;

/** 3인칭 자세. 머리와 다리는 바닐라에 맡기고 두 팔과 몸통 비틀기만 덧입힌다. 각도는 라디안. */
public final class BodyPose {
	private BodyPose() {
	}

	public static void apply(BipedEntityModel<?> model, PlayerEntity player) {
		if (!ForearmSawGauntletItem.isHeld(player)) {
			return;
		}
		ClientGauntletState state = ClientGauntletState.of(player);
		Anim anim = state.anim();
		float p = state.progress(), open = state.open();
		float twist = 0f;
		if (anim != Anim.NONE && anim != Anim.RETRACT) {
			float side = state.leads(false) ? 1f : -1f;
			twist = side * switch (anim) {
				case SWING -> keys(p, 0, 0, 0.28f, -0.55f, 0.36f, -0.55f, 0.6f, 0.6f, 0.74f, 0.5f, 1, 0);
				case RETURN -> keys(p, 0, 0, 0.22f, 0.5f, 0.56f, -0.5f, 1, 0);
				case DASH -> keys(p, 0, 0, 0.16f, 0.35f, 0.34f, -0.5f, 0.66f, -0.5f, 1, 0);
				default -> 0f;
			};
		}
		if (twist != 0f) {
			model.body.yaw = twist;
			model.rightArm.pivotZ = MathHelper.sin(twist) * 5f;
			model.rightArm.pivotX = -MathHelper.cos(twist) * 5f;
			model.leftArm.pivotZ = -MathHelper.sin(twist) * 5f;
			model.leftArm.pivotX = MathHelper.cos(twist) * 5f;
		}
		arm(model.rightArm, 1f, anim, state.leads(false), p, open, twist);
		arm(model.leftArm, -1f, anim, state.leads(true), p, open, twist);
	}

	/** side 는 오른팔 1, 왼팔 -1. yaw+ 는 바깥쪽으로 벌리기다. */
	private static void arm(ModelPart arm, float side, Anim anim, boolean lead, float p, float open, float twist) {
		// 전개 대기: 두 팔뚝을 조금 들어 날을 바깥으로 보인다
		float weight = open, pitch = -0.62f, yaw = -0.12f, roll = 0.16f;
		switch (anim) {
			case SWING -> {
				weight = 1f;
				pitch = lead ? keys(p, 0, -0.62f, 0.28f, -1.05f, 0.36f, -1.05f, 0.6f, -1.65f, 0.76f, -1.6f, 1, -0.62f) : keys(p, 0, -0.62f, 0.5f, -0.35f, 1, -0.62f);
				yaw = lead ? keys(p, 0, -0.12f, 0.28f, -1.15f, 0.36f, -1.15f, 0.6f, 0.95f, 0.76f, 1.1f, 1, -0.12f) : -0.12f;
			}
			case RETURN -> {
				weight = 1f;
				pitch = lead ? keys(p, 0, -0.62f, 0.22f, -1.55f, 0.56f, -1.2f, 0.72f, -1.1f, 1, -0.62f) : -0.4f;
				yaw = lead ? keys(p, 0, -0.12f, 0.22f, 1.0f, 0.56f, -1.1f, 0.72f, -1.1f, 1, -0.12f) : -0.12f;
			}
			case DASH -> {
				weight = 1f;
				pitch = lead ? keys(p, 0, 0f, 0.16f, -0.5f, 0.34f, -1.45f, 0.66f, -1.45f, 1, -0.62f) : keys(p, 0, 0f, 0.34f, 0.75f, 0.66f, 0.75f, 1, -0.62f);
				yaw = lead ? keys(p, 0, 0f, 0.16f, 0.3f, 0.34f, -1.05f, 0.66f, -1.05f, 1, -0.12f) : 0f;
			}
			case OVERLOAD -> {
				weight = 1f;
				pitch = keys(p, 0, -0.62f, 0.17f, -1.4f, 0.26f, -1.45f, 0.345f, -1.6f, 0.6f, -1.55f, 1, 0f);
				yaw = keys(p, 0, -0.12f, 0.17f, -0.85f, 0.26f, -0.9f, 0.345f, 1.15f, 0.6f, 1.1f, 1, 0f);
			}
			default -> {
			}
		}
		arm.pitch = MathHelper.lerp(weight, arm.pitch, pitch);
		arm.yaw = MathHelper.lerp(weight, arm.yaw, yaw * side + twist);
		arm.roll = MathHelper.lerp(weight, arm.roll, roll * side);
	}

	/** (시간, 값) 쌍을 부드럽게 잇는다. */
	private static float keys(float t, float... k) {
		if (t <= k[0]) {
			return k[1];
		}
		for (int i = 2; i < k.length; i += 2) {
			if (t <= k[i]) {
				float f = (t - k[i - 2]) / Math.max(1.0e-4f, k[i] - k[i - 2]);
				return MathHelper.lerp(f * f * (3f - 2f * f), k[i - 1], k[i + 1]);
			}
		}
		return k[k.length - 1];
	}
}
