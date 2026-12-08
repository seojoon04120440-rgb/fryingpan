package kr.soundwave.client;

import dev.kosmx.playerAnim.api.PartKey;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.AnimationStack;
import dev.kosmx.playerAnim.core.util.Vec3f;
import kr.soundwave.SoundwaveMod;
import kr.soundwave.StageMountEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * 1인칭 드럼: 3인칭과 똑같은 팔·스틱 자세(playerAnimator 동작)를 내 몸 기준으로 그린다.
 * 앉아 있으면 실제 몸 위치 그대로라 스틱이 눈앞의 실제 세트(월드에 놓인 모델)를 때린다. 어깨는 눈 바로 옆이라
 * 팔 전체를 그리면 화면을 덮으므로 아래팔(팔꿈치 아래)만 그린다.
 * 서 있으면 팔을 화면 아래쪽으로 내려 앞이 보이게 그린다 (1.5.2: 너무 가린다는 의견).
 * 신디사이저(미니 건반), 바이올린(턱 아래 바이올린 + 활), 알토 색소폰도 같은 방법으로 그린다.
 */
final class DrumFirstPerson {
	/** 눈 → 목(모델 원점) 높이 (블록): 눈높이 1.62, 목 1.5 */
	private static final float EYE_TO_NECK = 0.12F;
	/** 서 있을 때: 몸을 조금 숙여 보는 각도, 그리고 팔을 내리고(아래) 앞으로 미는 거리 (블록) */
	private static final float STAND_TILT = 18.0F;
	private static final float STAND_DOWN = 0.45F;
	private static final float STAND_AHEAD = 0.42F;
	/** 앉아 있을 때 그리는 아래팔: 팔 모델에서 이 픽셀부터 손끝(10)까지 */
	private static final float FOREARM_FROM = 5.0F;

	private DrumFirstPerson() {
	}

	static void render(AbstractClientPlayerEntity player, float tickDelta, float pitch, float equipProgress,
			MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		if (player.isInvisible()) {
			return;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (!(client.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerEntityRenderer renderer)) {
			return;
		}
		PlayerEntityModel model = renderer.getModel();
		AnimationStack anim = DrumSticks.stack(player);
		boolean seated = player.getVehicle() instanceof StageMountEntity;     // 드럼 의자에 앉았거나 신디사이저·DJ 덱 앞에 섰다
		boolean synth = player.getMainHandStack().isOf(SoundwaveMod.STAGE_SYNTH);
		boolean violin = player.getMainHandStack().isOf(SoundwaveMod.CONCERT_VIOLIN);
		boolean alto = player.getMainHandStack().isOf(SoundwaveMod.ALTO_SAXOPHONE);
		boolean dj = player.getMainHandStack().isOf(SoundwaveMod.DJ_CONTROLLER);
		boolean vocal = player.getMainHandStack().isOf(SoundwaveMod.VOCAL_MIC);
		matrices.push();
		if (seated) {
			float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw);
			float turn = MathHelper.wrapDegrees(player.getYaw(tickDelta) - bodyYaw);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(turn));
			matrices.translate(0.0F, -EYE_TO_NECK, 0.0F);
		} else {
			matrices.translate(0.0F, -0.6F * equipProgress, 0.0F);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(STAND_TILT));
			matrices.translate(0.0F, -STAND_DOWN, -STAND_AHEAD);
		}
		matrices.scale(-1.0F, -1.0F, 1.0F); // 모델 공간: +X 왼쪽, +Y 아래, -Z 앞
		VertexConsumer skin = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(player.getSkinTextures().texture()));
		arm(matrices, skin, light, player, model, anim, true, tickDelta, seated);
		arm(matrices, skin, light, player, model, anim, false, tickDelta, seated);
		if (vocal) {
			if (!seated) {
				VocalProps.renderMic(matrices, vertexConsumers, light, player, anim, model.rightArm, tickDelta);
			}
		} else if (dj) {
			if (!seated) {
				DjProps.renderPad(matrices, vertexConsumers, light, player, anim, model.leftArm, tickDelta);
			}
		} else if (alto) {
			SaxProps.render(matrices, vertexConsumers, light, player, anim, null, tickDelta);
		} else if (violin) {
			ViolinProps.render(matrices, vertexConsumers, light, player, anim, null, model.rightArm, model.leftArm, tickDelta);
		} else if (synth) {
			if (!seated) {
				SynthProps.renderMini(matrices, vertexConsumers, light, player, anim, model.leftArm, tickDelta);
			}
		} else {
			DrumSticks.render(matrices, vertexConsumers, light, player, anim, model.rightArm, true, tickDelta);
			DrumSticks.render(matrices, vertexConsumers, light, player, anim, model.leftArm, false, tickDelta);
		}
		matrices.pop();
	}

	/** 동작이 정한 팔(과 소매)을 그 자리에 그린다. 그린 뒤에도 팔은 그 자세로 남아 스틱이 따라 붙는다. */
	private static void arm(MatrixStack matrices, VertexConsumer skin, int light, AbstractClientPlayerEntity player,
			PlayerEntityModel model, AnimationStack anim, boolean right, float tickDelta, boolean forearm) {
		ModelPart arm = right ? model.rightArm : model.leftArm;
		ModelPart sleeve = right ? model.rightSleeve : model.leftSleeve;
		PartKey key = right ? PartKey.RIGHT_ARM : PartKey.LEFT_ARM;
		arm.resetTransform();
		arm.visible = true;
		if (anim != null && anim.isActive()) {
			Vec3f pos = DrumSticks.transform(anim, key, TransformType.POSITION, tickDelta,
					new Vec3f(arm.pivotX, arm.pivotY, arm.pivotZ));
			Vec3f rot = DrumSticks.transform(anim, key, TransformType.ROTATION, tickDelta, new Vec3f(-0.6F, 0.0F, 0.0F));
			arm.pivotX = pos.getX();
			arm.pivotY = pos.getY();
			arm.pivotZ = pos.getZ();
			arm.pitch = rot.getX();
			arm.yaw = rot.getY();
			arm.roll = rot.getZ();
		} else {
			arm.pitch = -0.6F;
		}
		sleeve.visible = player.isPartVisible(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);
		String child = right ? "right_sleeve" : "left_sleeve";
		boolean nested = arm.hasChild(child);
		float px = arm.pivotX;
		float py = arm.pivotY;
		float pz = arm.pivotZ;
		if (forearm) {
			// 팔(-2~10픽셀)을 길이 방향으로 줄이고 밀어 FOREARM_FROM~10 만 보이게: 손 끝 자리는 그대로
			float scale = (10.0F - FOREARM_FROM) / 12.0F;
			float shift = FOREARM_FROM + 2.0F * scale;
			org.joml.Vector3f d = new org.joml.Quaternionf().rotationZYX(arm.roll, arm.yaw, arm.pitch)
					.transform(new org.joml.Vector3f(0.0F, shift, 0.0F));
			arm.pivotX += d.x;
			arm.pivotY += d.y;
			arm.pivotZ += d.z;
			arm.yScale = scale;
		}
		arm.render(matrices, skin, light, OverlayTexture.DEFAULT_UV);
		if (!nested && sleeve.visible) { // 소매가 팔과 따로인 판: 같은 자세로 맞춰 그린다.
			sleeve.copyTransform(arm);
			sleeve.yScale = arm.yScale;
			sleeve.render(matrices, skin, light, OverlayTexture.DEFAULT_UV);
			sleeve.yScale = 1.0F;
		}
		// 스틱은 원래 팔 자세에 붙인다.
		arm.pivotX = px;
		arm.pivotY = py;
		arm.pivotZ = pz;
		arm.yScale = 1.0F;
	}
}
