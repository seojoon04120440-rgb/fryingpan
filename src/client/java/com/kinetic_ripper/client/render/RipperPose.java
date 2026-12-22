package com.kinetic_ripper.client.render;

import com.kinetic_ripper.client.ClientRipperState;
import com.kinetic_ripper.client.ClientRipperState.Anim;
import com.kinetic_ripper.item.KineticRipperItem;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** 1인칭·3인칭 동작을 정하는 곳. 숫자는 (진행도, 값) 키프레임이다. */
public final class RipperPose {
	private RipperPose() {
	}

	/** 3인칭. 각도는 라디안이고 yaw+ 가 오른쪽이다. */
	public static void apply(BipedEntityModel<?> model, PlayerEntity player) {
		if (!KineticRipperItem.isHeld(player)) {
			return;
		}
		ClientRipperState state = ClientRipperState.of(player);
		Anim anim = state.anim();
		float p = state.progress();
		boolean right = player.getMainArm() == Arm.RIGHT;
		float side = right ? 1f : -1f;
		ModelPart arm = right ? model.rightArm : model.leftArm;
		ModelPart off = right ? model.leftArm : model.rightArm;
		float weight, pitch, yaw, roll = 0f, body = 0f;
		boolean both = false;
		switch (anim) {
			case SLASH_RIGHT -> {
				weight = Keys.at(p, 0, 0, 0.1f, 1, 0.65f, 1, 1, 0);
				pitch = Keys.at(p, 0, -1.3f, 0.5f, -1.5f, 1, -0.9f);
				yaw = Keys.at(p, 0.12f, -1.25f, 0.5f, 0.95f, 1, 0.3f);
				body = Keys.at(p, 0, 0, 0.12f, -0.55f, 0.5f, 0.6f, 1, 0);
			}
			case SLASH_LEFT -> {
				weight = Keys.at(p, 0, 0, 0.1f, 1, 0.65f, 1, 1, 0);
				pitch = Keys.at(p, 0, -1.6f, 0.5f, -1.35f, 1, -0.9f);
				yaw = Keys.at(p, 0.12f, 1.05f, 0.5f, -1.2f, 1, -0.3f);
				body = Keys.at(p, 0, 0, 0.12f, 0.6f, 0.5f, -0.6f, 1, 0);
			}
			case SPIN -> {
				weight = Keys.at(p, 0, 0, 0.1f, 1, 0.75f, 1, 1, 0);
				pitch = -1.5f;
				yaw = Keys.at(p, 0.1f, 0.9f, 0.7f, 0.7f, 1, 0);
				roll = 0.15f * side;
				body = Keys.at(p, 0, 0, 0.1f, 0.5f, 0.75f, 0.2f, 1, 0);
			}
			case DIVE -> {
				weight = Keys.at(p, 0, 0, 0.1f, 1, 0.75f, 1, 1, 0);
				pitch = Keys.at(p, 0, -2.7f, 0.2f, -2.9f, 0.5f, -0.75f, 1, -0.6f);
				yaw = Keys.at(p, 0, 0, 0.5f, -0.25f, 1, 0);
			}
			case HOOK -> {
				weight = Keys.at(p, 0, 1, 0.6f, 1, 1, 0);
				pitch = model.head.pitch - 1.57f - Keys.at(p, 0, 0, 0.2f, 0.35f, 0.7f, 0);
				yaw = model.head.yaw * side;
			}
			case OVERDRIVE -> {
				float t = ClientRipperState.now();
				weight = Keys.at(p, 0, 0, 0.08f, 1, 0.9f, 1, 1, 0);
				pitch = model.head.pitch - 1.5f + MathHelper.sin(t * 5.1f) * 0.05f;
				yaw = model.head.yaw * side - 0.2f + MathHelper.sin(t * 4.3f) * 0.04f;
				both = true;
			}
			default -> {
				if (!state.hookActive) {
					return;
				}
				// 줄에 끌려가는 동안은 팔을 앞으로 뻗는다
				weight = 1f;
				pitch = model.head.pitch - 1.57f;
				yaw = model.head.yaw * side;
			}
		}
		// 왼손잡이는 좌우를 뒤집는다
		body *= side;
		if (body != 0f) {
			model.body.yaw = body;
			model.rightArm.pivotZ = MathHelper.sin(body) * 5f;
			model.rightArm.pivotX = -MathHelper.cos(body) * 5f;
			model.leftArm.pivotZ = -MathHelper.sin(body) * 5f;
			model.leftArm.pivotX = MathHelper.cos(body) * 5f;
			off.yaw += body;
		}
		arm.pitch = MathHelper.lerp(weight, arm.pitch, pitch);
		arm.yaw = MathHelper.lerp(weight, arm.yaw, yaw * side);
		arm.roll = MathHelper.lerp(weight, arm.roll, roll);
		if (both) {
			off.pitch = MathHelper.lerp(weight, off.pitch, pitch + 0.1f);
			off.yaw = MathHelper.lerp(weight, off.yaw, (model.head.yaw * side + 0.65f) * side);
		}
	}

	/** 피니셔의 몸 회전(도). 다 돌면 360 = 0 이라 끊김이 없다. */
	public static float bodySpin(PlayerEntity player) {
		if (!KineticRipperItem.isHeld(player)) {
			return 0f;
		}
		ClientRipperState state = ClientRipperState.of(player);
		if (state.anim() != Anim.SPIN) {
			return 0f;
		}
		float spin = Keys.at(state.progress(), 0.05f, 0, 0.72f, 360);
		return player.getMainArm() == Arm.RIGHT ? spin : -spin;
	}

	/** 1인칭. 기준 위치에서 얼마나 움직일지를 행렬에 곱한다. */
	public static void applyFirstPerson(MatrixStack matrices, ClientRipperState state, boolean right) {
		float p = state.progress();
		float x = 0, y = 0, z = 0, yaw = 0, pitch = 0, roll = 0;
		switch (state.anim()) {
			case SLASH_RIGHT -> {
				x = Keys.at(p, 0, 0, 0.14f, -0.72f, 0.48f, 0.12f, 1, 0);
				y = Keys.at(p, 0, 0, 0.14f, 0.16f, 0.48f, 0.02f, 1, 0);
				z = Keys.at(p, 0, 0, 0.3f, -0.3f, 1, 0);
				yaw = Keys.at(p, 0, 0, 0.14f, 38, 0.48f, -26, 1, 0);
				roll = Keys.at(p, 0, 0, 0.14f, 35, 0.48f, -30, 1, 0);
			}
			case SLASH_LEFT -> {
				x = Keys.at(p, 0, 0, 0.14f, 0.12f, 0.48f, -0.78f, 1, 0);
				y = Keys.at(p, 0, 0, 0.14f, 0.2f, 0.48f, 0.04f, 1, 0);
				z = Keys.at(p, 0, 0, 0.3f, -0.3f, 1, 0);
				yaw = Keys.at(p, 0, 0, 0.14f, -24, 0.48f, 42, 1, 0);
				roll = Keys.at(p, 0, 0, 0.14f, -40, 0.48f, 45, 1, 0);
			}
			case SPIN -> {
				x = Keys.at(p, 0, 0, 0.12f, 0.12f, 0.4f, -0.75f, 0.7f, -0.2f, 1, 0);
				y = Keys.at(p, 0, 0, 0.12f, 0.05f, 0.4f, 0.28f, 1, 0);
				z = Keys.at(p, 0, 0, 0.4f, -0.4f, 1, 0);
				yaw = Keys.at(p, 0, 0, 0.12f, -26, 0.4f, 48, 0.7f, 15, 1, 0);
				roll = Keys.at(p, 0, 0, 0.12f, -60, 0.4f, 80, 1, 0);
			}
			case DIVE -> {
				x = Keys.at(p, 0, 0, 0.2f, -0.3f, 0.7f, -0.35f, 1, 0);
				y = Keys.at(p, 0, 0, 0.18f, 0.3f, 0.42f, -0.02f, 1, 0);
				z = Keys.at(p, 0, 0, 0.42f, -0.35f, 1, 0);
				pitch = Keys.at(p, 0, 0, 0.18f, 34, 0.42f, -18, 1, 0);
			}
			case HOOK -> {
				z = Keys.at(p, 0, 0, 0.18f, 0.3f, 1, 0);
				pitch = Keys.at(p, 0, 0, 0.18f, 16, 1, 0);
			}
			case OVERDRIVE -> {
				float t = ClientRipperState.now();
				float w = Keys.at(p, 0, 0, 0.1f, 1, 0.88f, 1, 1, 0);
				x = w * (-0.42f + MathHelper.sin(t * 5.3f) * 0.018f);
				y = w * (0.12f + MathHelper.sin(t * 6.1f) * 0.018f);
				z = w * -0.25f;
				yaw = w * 6;
				roll = w * (10 + MathHelper.sin(t * 4.1f) * 3);
			}
			default -> {
				if (state.hookActive) {
					x = -0.08f;
					z = -0.18f;
					y = 0.04f + MathHelper.sin(ClientRipperState.now() * 1.9f) * 0.01f;
				}
			}
		}
		float side = right ? 1f : -1f;
		matrices.translate(x * side, y, z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw * side));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll * side));
	}
}
