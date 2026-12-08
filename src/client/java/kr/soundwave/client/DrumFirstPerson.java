package kr.soundwave.client;

import dev.kosmx.playerAnim.api.PartKey;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.AnimationStack;
import dev.kosmx.playerAnim.core.util.Vec3f;
import kr.soundwave.DrumSeatEntity;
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
 * 앉아 있으면 실제 몸 위치 그대로라 스틱이 눈앞의 실제 세트(월드에 놓인 모델)를 때린다.
 * 서 있으면 팔이 화면 아래로 보이도록, 고개를 조금 숙인 것처럼 몸을 화면 쪽으로 들어 올려 그린다.
 */
final class DrumFirstPerson {
	/** 눈 → 목(모델 원점) 높이 (블록): 눈높이 1.62, 목 1.5 */
	private static final float EYE_TO_NECK = 0.12F;
	/** 서 있을 때 팔을 보이게 하려고 몸을 숙여 보는 각도 */
	private static final float STAND_TILT = 48.0F;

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
		boolean seated = player.getVehicle() instanceof DrumSeatEntity;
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
			matrices.translate(0.0F, -EYE_TO_NECK + 0.05F, 0.06F);
		}
		matrices.scale(-1.0F, -1.0F, 1.0F); // 모델 공간: +X 왼쪽, +Y 아래, -Z 앞
		VertexConsumer skin = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(player.getSkinTextures().texture()));
		arm(matrices, skin, light, player, model, anim, true, tickDelta);
		arm(matrices, skin, light, player, model, anim, false, tickDelta);
		DrumSticks.render(matrices, vertexConsumers, light, player, anim, model.rightArm, true, tickDelta);
		DrumSticks.render(matrices, vertexConsumers, light, player, anim, model.leftArm, false, tickDelta);
		matrices.pop();
	}

	/** 동작이 정한 팔(과 소매)을 그 자리에 그린다. 그린 뒤에도 팔은 그 자세로 남아 스틱이 따라 붙는다. */
	private static void arm(MatrixStack matrices, VertexConsumer skin, int light, AbstractClientPlayerEntity player,
			PlayerEntityModel model, AnimationStack anim, boolean right, float tickDelta) {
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
		arm.render(matrices, skin, light, OverlayTexture.DEFAULT_UV);
		if (!nested && sleeve.visible) { // 소매가 팔과 따로인 판: 같은 자세로 맞춰 그린다.
			sleeve.copyTransform(arm);
			sleeve.render(matrices, skin, light, OverlayTexture.DEFAULT_UV);
		}
	}
}
