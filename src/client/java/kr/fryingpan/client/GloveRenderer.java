package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** 팔 모델 좌표(픽셀)에 맞춰 장갑과 맨팔 윗부분을 직접 그린다. */
final class GloveRenderer {
	static final Identifier TEXTURE = FryingPanMod.id("textures/item/rubber_gloves.png");

	/** 1인칭에서 그리는 팔의 어깨 쪽 끝 (팔 모델 픽셀) */
	private static final float SHOULDER = -13.0F;

	private GloveRenderer() {
	}

	/** 좌우와 팔 굵기에 맞춘 x 좌표. 입력은 넓은 팔의 오른팔 기준 */
	static float armX(float x, boolean right, boolean slim) {
		float fitted = slim ? 1.0F + (x - 1.0F) * 0.75F : x;
		return right ? fitted : -fitted;
	}

	/**
	 * @param bulk 갑옷 위에 보이도록 굵기를 키우는 비율 (평소 1)
	 */
	static void drawGlove(MatrixStack matrices, VertexConsumer consumer, int light, int overlay,
			boolean right, boolean slim, float bulk) {
		MatrixStack.Entry entry = matrices.peek();
		for (float[] box : GloveData.BOXES) {
			float a = armX(-1.0F + (box[0] + 1.0F) * bulk, right, slim);
			float b = armX(-1.0F + (box[3] + 1.0F) * bulk, right, slim);
			float x0 = Math.min(a, b);
			float x1 = Math.max(a, b);
			float y0 = box[1];
			float y1 = box[4];
			float z0 = box[2] * bulk;
			float z1 = box[5] * bulk;
			// 왼팔은 거울상이라 바깥쪽과 안쪽 면이 바뀐다.
			int minusX = (int) box[right ? 8 : 9];
			int plusX = (int) box[right ? 9 : 8];

			tile(consumer, entry, light, overlay, (int) box[6], 0, 0, -1,
					x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
			tile(consumer, entry, light, overlay, (int) box[7], 0, 0, 1,
					x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1);
			tile(consumer, entry, light, overlay, minusX, -1, 0, 0,
					x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1);
			tile(consumer, entry, light, overlay, plusX, 1, 0, 0,
					x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
			tile(consumer, entry, light, overlay, (int) box[10], 0, -1, 0,
					x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0);
			tile(consumer, entry, light, overlay, (int) box[11], 0, 1, 0,
					x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
		}
	}

	private static void tile(VertexConsumer consumer, MatrixStack.Entry entry, int light, int overlay, int region,
			float nx, float ny, float nz, float... p) {
		float u0 = (region % 4) * 0.25F + 0.001F;
		float v0 = (region / 4) * 0.25F + 0.001F;
		quad(consumer, entry, light, overlay, u0, v0, u0 + 0.248F, v0 + 0.248F, nx, ny, nz, p);
	}

	/** 점 네 개는 텍스처의 왼쪽 위, 오른쪽 위, 오른쪽 아래, 왼쪽 아래 순서 */
	private static void quad(VertexConsumer consumer, MatrixStack.Entry entry, int light, int overlay,
			float u0, float v0, float u1, float v1, float nx, float ny, float nz, float[] p) {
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

	/**
	 * 장갑 위로 보이는 맨팔 (1인칭용). 스킨의 팔 부분 중 어깨 쪽 절반을 그린다.
	 *
	 * @param layer 겉옷 겹이면 true
	 */
	static void drawUpperArm(MatrixStack matrices, VertexConsumer consumer, int light, int overlay,
			boolean right, boolean slim, boolean layer) {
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
		// 팔꿈치부터 어깨까지. 뻗었을 때 잘린 끝이 보이지 않게 어깨 쪽은 윗줄을 늘여 길게 잇는다.
		sides(consumer, entry, light, overlay, u, v + 4, w, 6, x0, -2.0F, z0, x1, 4.0F, z1);
		sides(consumer, entry, light, overlay, u, v + 4, w, 2, x0, SHOULDER, z0, x1, -2.0F, z1);
		skin(consumer, entry, light, overlay, u + 4, v, w, 4, 0, -1, 0,
				x0, SHOULDER, z1, x1, SHOULDER, z1, x1, SHOULDER, z0, x0, SHOULDER, z0);
	}

	/** 맨팔 전체 (1인칭용). 윗부분에 손까지 이어 그린다. */
	static void drawArm(MatrixStack matrices, VertexConsumer consumer, int light, int overlay,
			boolean right, boolean slim, boolean layer) {
		drawUpperArm(matrices, consumer, light, overlay, right, slim, layer);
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
		quad(consumer, entry, light, overlay, u / 64.0F, v / 64.0F, (u + width) / 64.0F, (v + height) / 64.0F,
				nx, ny, nz, p);
	}
}
