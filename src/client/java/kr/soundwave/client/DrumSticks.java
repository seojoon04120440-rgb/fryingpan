package kr.soundwave.client;

import java.util.List;

import dev.kosmx.playerAnim.api.PartKey;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.AnimationStack;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import kr.soundwave.SoundwaveMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.MathHelper;
import org.joml.Quaternionf;

/**
 * 드럼 스틱 두 개. 스틱은 팔 끝 주먹 가운데에 쥐고, 각도는 playerAnimator 동작의 "rightStick"/"leftStick" 부분을 읽는다
 * (tools/gen_drum_anims.py: 손목을 함께 풀어 스틱 끝이 북·심벌에 닿게 했다). 3인칭과 1인칭이 같은 계산을 쓴다.
 * 스틱 모델은 쥐는 곳이 (8,8,8), 끝이 -Z 쪽 (tools/gen_drums.py).
 */
final class DrumSticks {
	/** 팔 안에서 주먹 가운데 (픽셀) */
	private static final float HAND_Y = 9.5F;
	private static final float R_HAND_X = -1.0F;
	private static final float L_HAND_X = 1.0F;
	/** 동작이 없을 때 스틱 각도 (도): 손목 pitch, 안쪽 yaw */
	private static final float REST_PITCH = 30.0F;
	private static final float REST_IN = 18.0F;
	private static final PartKey RIGHT_STICK = PartKey.keyForId("rightStick");
	private static final PartKey LEFT_STICK = PartKey.keyForId("leftStick");
	private static ItemStack stick;
	/** playerAnimator 가 값을 못 주면(버전이 달라 API 가 바뀐 경우) 기본 자세로 그리고 다시 묻지 않는다. */
	private static boolean broken;

	private DrumSticks() {
	}

	static ItemStack model(int cmd) {
		ItemStack stack = new ItemStack(SoundwaveMod.FULL_DRUM_KIT);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of((float) cmd), List.of(), List.of(), List.of()));
		return stack;
	}

	private static ItemStack stick() {
		if (stick == null) {
			stick = model(2);
		}
		return stick;
	}

	static AnimationStack stack(AbstractClientPlayerEntity player) {
		try {
			return PlayerAnimationAccess.getPlayerAnimLayer(player);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/** 지금 동작이 정한 부분의 값 (회전은 라디안). 동작이 그 부분을 건드리지 않으면 fallback */
	static Vec3f transform(AnimationStack anim, PartKey part, TransformType type, float tickDelta, Vec3f fallback) {
		if (anim == null || broken || !anim.isActive()) {
			return fallback;
		}
		try {
			return anim.get3DTransform(part, type, tickDelta, fallback);
		} catch (Throwable e) { // 게임이 튕기지 않게
			broken = true;
			return fallback;
		}
	}

	/** arm 이 이미 자세를 잡은 팔(3인칭 모델 또는 1인칭에서 직접 맞춘 팔)일 때, 그 주먹에 스틱을 그린다. */
	static void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
			AbstractClientPlayerEntity player, AnimationStack anim, ModelPart arm, boolean right, float tickDelta) {
		float in = (right ? -REST_IN : REST_IN) * MathHelper.RADIANS_PER_DEGREE;
		Vec3f rot = transform(anim, right ? RIGHT_STICK : LEFT_STICK, TransformType.ROTATION, tickDelta,
				new Vec3f(REST_PITCH * MathHelper.RADIANS_PER_DEGREE, in, 0.0F));
		matrices.push();
		arm.rotate(matrices);
		matrices.translate((right ? R_HAND_X : L_HAND_X) / 16.0F, HAND_Y / 16.0F, 0.0F);
		matrices.multiply(new Quaternionf().rotationZYX(rot.getZ(), rot.getY(), rot.getX()));
		MinecraftClient.getInstance().getItemRenderer().renderItem(stick(), ModelTransformationMode.NONE, light,
				OverlayTexture.DEFAULT_UV, matrices, vertexConsumers, player.getWorld(), 0);
		matrices.pop();
	}
}
