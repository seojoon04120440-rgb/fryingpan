package kr.hwando.client.hud;

/**
 * 마름모 스태미나 게이지의 모양. 마인크래프트 클래스를 쓰지 않아 tools/Preview.java 에서도 같은 그림이 나온다.
 *
 * <p>가로로 긴 얇은 마름모 안에 같은 비율의 마름모가 들어 있고, 스태미나가 줄면 안쪽 마름모가 가운데로 오므라든다.
 */
public final class StaminaGauge {
	public static final float HALF_WIDTH = 27.0F;
	public static final float HALF_HEIGHT = 3.6F;

	/** 색은 0xRRGGBB, alpha 는 0~1. */
	public interface Sink {
		void triangle(float x0, float y0, float x1, float y1, float x2, float y2, int rgb, float alpha);
	}

	private StaminaGauge() {
	}

	/**
	 * @param fill 지금 남은 비율
	 * @param ghost 방금 쓴 만큼을 잠깐 보여 주는 비율 (fill 이상)
	 * @param exhausted 탈진 여부
	 * @param blink 탈진 때 점멸 0~1
	 * @param alpha 전체 투명도
	 */
	public static void draw(Sink out, float cx, float cy, float fill, float ghost, boolean exhausted, float blink, float alpha) {
		float w = HALF_WIDTH;
		float h = HALF_HEIGHT;
		// 바탕 그림자와 칸
		diamond(out, cx, cy, w + 3.6F, h + 1.5F, 0x000000, 0.22F * alpha);
		diamond(out, cx, cy, w, h, exhausted ? mix(0x1A0B0B, 0x4A1010, blink) : 0x121317, 0.62F * alpha);

		float g = clamp(ghost);
		float f = clamp(fill);
		if (g > f + 0.004F) {
			part(out, cx, cy, w, h, g, 0xE9DFC8, 0.42F * alpha);
		}
		if (f > 0.004F) {
			int color = exhausted ? mix(0x7A1512, 0xF0382C, blink) : f < 0.30F ? mix(0xB4452C, 0xC9CDD6, f / 0.30F) : 0xC9CDD6;
			part(out, cx, cy, w, h, f, color, 0.95F * alpha);
			// 윗면을 밝게 해 벼린 날처럼
			upper(out, cx, cy, w, h, f, 0xFFFFFF, (exhausted ? 0.12F : 0.30F) * alpha);
		}
		int line = exhausted ? mix(0x8E1C16, 0xFF5A48, blink) : 0x8D8674;
		outline(out, cx, cy, w + 1.5F, h + 0.75F, 0.55F, line, (exhausted ? 0.95F : 0.80F) * alpha);
		// 양 끝의 작은 마름모
		for (int side = -1; side <= 1; side += 2) {
			diamond(out, cx + side * (w + 5.2F), cy, 1.7F, 1.7F, line, 0.90F * alpha);
		}
	}

	/** 안쪽에 여백을 두고 비율만큼 오므라든 마름모. */
	private static void part(Sink out, float cx, float cy, float w, float h, float ratio, int rgb, float alpha) {
		diamond(out, cx, cy, (w - 2.2F) * ratio, (h - 0.55F) * height(ratio), rgb, alpha);
	}

	private static void upper(Sink out, float cx, float cy, float w, float h, float ratio, int rgb, float alpha) {
		float hw = (w - 2.2F) * ratio;
		float hh = (h - 0.55F) * height(ratio);
		out.triangle(cx - hw, cy, cx + hw, cy, cx, cy - hh, rgb, alpha);
	}

	/** 거의 비었을 때만 높이도 줄어든다. */
	private static float height(float ratio) {
		return Math.min(1.0F, 0.35F + ratio * 4.0F);
	}

	private static void diamond(Sink out, float cx, float cy, float w, float h, int rgb, float alpha) {
		out.triangle(cx - w, cy, cx + w, cy, cx, cy - h, rgb, alpha);
		out.triangle(cx - w, cy, cx, cy + h, cx + w, cy, rgb, alpha);
	}

	private static void outline(Sink out, float cx, float cy, float w, float h, float t, int rgb, float alpha) {
		float iw = w - t * w / h;
		float ih = h - t;
		float[][] outer = {{-w, 0}, {0, h}, {w, 0}, {0, -h}};
		float[][] inner = {{-iw, 0}, {0, ih}, {iw, 0}, {0, -ih}};
		for (int i = 0; i < 4; i++) {
			int j = (i + 1) % 4;
			out.triangle(cx + outer[i][0], cy + outer[i][1], cx + outer[j][0], cy + outer[j][1], cx + inner[j][0], cy + inner[j][1], rgb, alpha);
			out.triangle(cx + outer[i][0], cy + outer[i][1], cx + inner[j][0], cy + inner[j][1], cx + inner[i][0], cy + inner[i][1], rgb, alpha);
		}
	}

	private static int mix(int a, int b, float t) {
		float k = clamp(t);
		int out = 0;
		for (int shift = 16; shift >= 0; shift -= 8) {
			int x = a >> shift & 255;
			int y = b >> shift & 255;
			out |= Math.round(x + (y - x) * k) << shift;
		}
		return out;
	}

	private static float clamp(float v) {
		return Math.max(0.0F, Math.min(1.0F, v));
	}
}
