package kr.fryingpan.motion;

/**
 * 키프레임 보간. 각 칸은 {시간, 값1, 값2, …} 이다.
 * 칸마다 멈칫하지 않도록 같은 방향으로 이어지는 움직임은 속도를 유지하고(단조 3차 보간),
 * 방향이 바뀌는 칸과 처음·끝에서만 부드럽게 멈춘다. 키프레임 값을 넘어서지 않는다.
 */
public final class Keyframes {
	private Keyframes() {
	}

	/** t 시점의 값을 out[0..] 에 넣는다. (각 칸의 1번 값부터) */
	public static void sample(float[][] keys, float t, float[] out) {
		int count = Math.min(out.length, keys[0].length - 1);
		int i = 0;
		while (i < keys.length - 2 && t >= keys[i + 1][0]) {
			i++;
		}
		float h = Math.max(0.0001F, keys[i + 1][0] - keys[i][0]);
		float s = Math.max(0.0F, Math.min(1.0F, (t - keys[i][0]) / h));
		float s2 = s * s;
		float s3 = s2 * s;
		for (int k = 0; k < count; k++) {
			float from = keys[i][k + 1];
			float to = keys[i + 1][k + 1];
			float m0 = tangent(keys, i, k + 1);
			float m1 = tangent(keys, i + 1, k + 1);
			out[k] = (2.0F * s3 - 3.0F * s2 + 1.0F) * from + (s3 - 2.0F * s2 + s) * h * m0
					+ (-2.0F * s3 + 3.0F * s2) * to + (s3 - s2) * h * m1;
		}
	}

	private static float tangent(float[][] keys, int i, int k) {
		if (i <= 0 || i >= keys.length - 1) {
			return 0.0F;
		}
		float before = keys[i][0] - keys[i - 1][0];
		float after = keys[i + 1][0] - keys[i][0];
		if (before <= 0.0F || after <= 0.0F) {
			return 0.0F;
		}
		float a = (keys[i][k] - keys[i - 1][k]) / before;
		float b = (keys[i + 1][k] - keys[i][k]) / after;
		if (a * b <= 0.0F) {
			return 0.0F;
		}
		float w1 = 2.0F * after + before;
		float w2 = after + 2.0F * before;
		return (w1 + w2) / (w1 / a + w2 / b);
	}
}
