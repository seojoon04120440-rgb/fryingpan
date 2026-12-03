package kr.soundwave.client;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.math.RotationAxis;

/** 1인칭에서 플레이어 스킨의 맨팔(겉옷 겹 포함)을 원하는 자리에 직접 그린다. (주방 무기 모드의 팔 그리기와 같은 방식) */
final class ArmMesh {
	/** 그리는 팔의 어깨 쪽 끝 (팔 모델 픽셀) */
	private static final float SHOULDER = -13.0F;

	private ArmMesh() {
	}

	/**
	 * 손 가운데가 (x, y, z)에 오고, 팔이 (pitch, yaw) 방향에서 손으로 뻗어 오도록 그린다.
	 * 팔 방향 = (-cos(pitch)·sin(yaw), sin(pitch), -cos(pitch)·cos(yaw)) (어깨 → 손)
	 */
	static void arm(AbstractClientPlayerEntity player, MatrixStack matrices, VertexConsumerProvider vertexConsumers,
			int light, boolean right, float x, float y, float z, float pitch, float yaw, float twist) {
		boolean slim = player.getSkinTextures().model() == SkinTextures.Model.SLIM;
		matrices.push();
		matrices.translate(x, y, z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F));
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F + twist));
		matrices.scale(0.75F, 0.75F, 0.75F);
		matrices.translate(-armX(-1.0F, right, slim) / 16.0F, -9.5F / 16.0F, 0.0F);
		RenderLayer skin = RenderLayer.getEntityTranslucent(player.getSkinTextures().texture());
		drawArm(matrices, vertexConsumers.getBuffer(skin), light, OverlayTexture.DEFAULT_UV, right, slim, false);
		if (player.isPartVisible(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE)) {
			drawArm(matrices, vertexConsumers.getBuffer(skin), light, OverlayTexture.DEFAULT_UV, right, slim, true);
		}
		matrices.pop();
	}

	static float armX(float x, boolean right, boolean slim) {
		float fitted = slim ? 1.0F + (x - 1.0F) * 0.75F : x;
		return right ? fitted : -fitted;
	}

	static void drawArm(MatrixStack matrices, VertexConsumer consumer, int light, int overlay, boolean right,
			boolean slim, boolean layer) {
		MatrixStack.Entry entry = matrices.peek();
		float grow = layer ? 0.25F : 0.0F;
		float a = armX(-3.0F, right, slim);
		float b = armX(1.0F, right, slim);
		float x0 = Math.min(a, b) - grow;
		float x1 = Math.max(a, b) + grow;
		float z0 = -2.0F - grow;
		float z1 = 2.0F + grow;
		int u = right ? 40 : (layer ? 48 : 32);
		int v = right ? (layer ? 32 : 16) : 48;
		int w = slim ? 3 : 4;
		// 팔꿈치부터 어깨까지 (윗줄을 늘여 길게 잇는다) + 손까지
		sides(consumer, entry, light, overlay, u, v + 4, w, 6, x0, -2.0F, z0, x1, 4.0F, z1);
		sides(consumer, entry, light, overlay, u, v + 4, w, 2, x0, SHOULDER, z0, x1, -2.0F, z1);
		skin(consumer, entry, light, overlay, u + 4, v, w, 4, 0, -1, 0,
				x0, SHOULDER, z1, x1, SHOULDER, z1, x1, SHOULDER, z0, x0, SHOULDER, z0);
		sides(consumer, entry, light, overlay, u, v + 10, w, 6, x0, 4.0F, z0, x1, 10.0F + grow, z1);
		skin(consumer, entry, light, overlay, u + 4 + w, v, w, 4, 0, 1, 0,
				x0, 10.0F + grow, z0, x1, 10.0F + grow, z0, x1, 10.0F + grow, z1, x0, 10.0F + grow, z1);
	}

	/** 스킨 전개도: 옆면 네 개가 한 줄에 -x, 앞, +x, 뒤 순서로 놓인다. */
	private static void sides(VertexConsumer consumer, MatrixStack.Entry entry, int light, int overlay,
			int u, int v, int w, int rows, float x0, float y0, float z0, float x1, float y1, float z1) {
		skin(consumer, entry, light, overlay, u, v, 4, rows, -1, 0, 0,
				x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1);
		skin(consumer, entry, light, overlay, u + 4, v, w, rows, 0, 0, -1,
				x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
		skin(consumer, entry, light, overlay, u + 4 + w, v, 4, rows, 1, 0, 0,
				x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
		skin(consumer, entry, light, overlay, u + 8 + w, v, w, rows, 0, 0, 1,
				x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1);
	}

	private static void skin(VertexConsumer consumer, MatrixStack.Entry entry, int light, int overlay,
			int u, int v, int width, int height, float nx, float ny, float nz, float... p) {
		float u0 = u / 64.0F;
		float v0 = v / 64.0F;
		float u1 = (u + width) / 64.0F;
		float v1 = (v + height) / 64.0F;
		vertex(consumer, entry, light, overlay, p[0], p[1], p[2], u0, v0, nx, ny, nz);
		vertex(consumer, entry, light, overlay, p[9], p[10], p[11], u0, v1, nx, ny, nz);
		vertex(consumer, entry, light, overlay, p[6], p[7], p[8], u1, v1, nx, ny, nz);
		vertex(consumer, entry, light, overlay, p[3], p[4], p[5], u1, v0, nx, ny, nz);
	}

	private static void vertex(VertexConsumer consumer, MatrixStack.Entry entry, int light, int overlay,
			float x, float y, float z, float u, float v, float nx, float ny, float nz) {
		consumer.vertex(entry, x / 16.0F, y / 16.0F, z / 16.0F).color(-1).texture(u, v).overlay(overlay).light(light)
				.normal(entry, nx, ny, nz);
	}
}
