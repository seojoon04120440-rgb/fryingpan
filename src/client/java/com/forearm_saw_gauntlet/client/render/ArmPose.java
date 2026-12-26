package com.forearm_saw_gauntlet.client.render;

/**
 * 1인칭 팔 자세. 카메라 좌표(x 오른쪽, y 위, -z 앞, 블록 단위)에서 주먹 끝과 팔꿈치 위치를 키프레임으로 정한다.
 * 마인크래프트 클래스를 쓰지 않는다. 왼팔은 x 를 뒤집은 거울 자세다.
 *
 * <p>휘두르기는 사용자가 보낸 영상에서 잰 것이다: 팔을 몸 앞으로 접고(약 0.2초), 바깥날을 앞세워 반대편 아래에서
 * 자기 쪽 위로 크게 긋는다(약 0.25초). 오른팔 다음에 왼팔.
 */
public final class ArmPose {
	public enum Anim {
		NONE(1), DASH(15), SWING(11), RETURN(10), OVERLOAD(24), RETRACT(9);

		/** 길이 (틱). */
		public final float length;

		Anim(float length) {
			this.length = length;
		}
	}

	// {진행도, 주먹 xyz, 팔꿈치 xyz, 손등 방향 xyz}
	private static final float[] REST = {0, 0.32f, -0.36f, -1.0f, 0.70f, -0.60f, -0.46f, -0.18f, 1f, 0.7f};
	private static final float[] READY = {0, 0.26f, -0.25f, -0.98f, 0.66f, -0.52f, -0.56f, -0.25f, 1f, 1.0f};

	private static final float[][] SWING = {
			READY,
			{0.26f, -0.42f, -0.50f, -0.74f, 0.22f, -0.27f, -0.70f, 0.05f, 1f, 1.3f},
			{0.34f, -0.40f, -0.47f, -0.78f, 0.24f, -0.26f, -0.70f, 0.05f, 1f, 1.3f},
			{0.46f, 0.00f, -0.20f, -1.10f, 0.40f, -0.40f, -0.62f, -0.1f, 1f, 1.1f},
			{0.58f, 0.66f, 0.10f, -0.98f, 0.62f, -0.36f, -0.56f, 0.0f, 1f, 1.0f},
			{0.74f, 0.88f, 0.12f, -0.72f, 0.78f, -0.38f, -0.42f, 0.0f, 1f, 1.3f},
			READY};
	/** 왼손에 물건이 있을 때: 오른팔이 바깥에서 안으로 되돌아 벤다. */
	private static final float[][] RETURN = {
			READY,
			{0.22f, 0.80f, 0.02f, -0.80f, 0.76f, -0.42f, -0.44f, 0.0f, 1f, 1.3f},
			{0.42f, 0.10f, -0.14f, -1.12f, 0.50f, -0.42f, -0.58f, -0.3f, 1f, 0.5f},
			{0.56f, -0.48f, -0.32f, -0.86f, 0.18f, -0.34f, -0.66f, -0.3f, 1f, 0.6f},
			{0.72f, -0.50f, -0.40f, -0.80f, 0.18f, -0.38f, -0.64f, -0.2f, 1f, 0.6f},
			READY};
	private static final float[][] SWING_OTHER = {READY, {0.3f, 0.48f, -0.58f, -0.84f, 0.90f, -0.76f, -0.36f, -0.16f, 1f, 0.45f},
			{0.6f, 0.50f, -0.60f, -0.80f, 0.88f, -0.80f, -0.32f, -0.16f, 1f, 0.45f}, READY};
	/** 전개 돌진: 팔뚝을 가로로 세워 바깥날을 앞세우고 들이받는다. */
	private static final float[][] DASH = {
			REST,
			{0.16f, 0.36f, -0.34f, -0.80f, 0.78f, -0.56f, -0.34f, -0.1f, 1f, 0.35f},
			{0.34f, -0.30f, -0.21f, -0.90f, 0.40f, -0.33f, -0.80f, 0f, 1f, 1.3f},
			{0.66f, -0.32f, -0.20f, -0.94f, 0.38f, -0.32f, -0.84f, 0f, 1f, 1.3f},
			READY};
	private static final float[][] DASH_OTHER = {
			REST,
			{0.16f, 0.36f, -0.34f, -0.82f, 0.78f, -0.56f, -0.34f, -0.1f, 1f, 0.35f},
			{0.34f, 0.52f, -0.44f, -0.66f, 0.86f, -0.52f, -0.20f, -0.1f, 1f, 0.35f},
			{0.66f, 0.54f, -0.46f, -0.64f, 0.88f, -0.54f, -0.18f, -0.1f, 1f, 0.35f},
			READY};
	/** 과부하: 두 팔을 X 로 모았다가 활짝 터뜨린다. */
	private static final float[][] OVERLOAD = {
			READY,
			{0.17f, -0.26f, -0.10f, -0.80f, 0.34f, -0.42f, -0.62f, 0.0f, 1f, 1.3f},
			{0.26f, -0.30f, -0.08f, -0.76f, 0.32f, -0.42f, -0.60f, 0.0f, 1f, 1.3f},
			{0.345f, 0.62f, 0.10f, -0.98f, 0.60f, -0.38f, -0.54f, 0.0f, 1f, 1.0f},
			{0.60f, 0.70f, 0.08f, -0.92f, 0.66f, -0.40f, -0.50f, 0.0f, 1f, 1.0f},
			REST};
	private static final float[][] RETRACT = {READY, {0.35f, 0.27f, -0.27f, -0.90f, 0.72f, -0.54f, -0.42f, -0.35f, 1f, 0.5f}, REST};

	private ArmPose() {
	}

	/** 이 동작에서 앞장서는 팔인가에 따라 키프레임을 고른다. */
	private static float[][] keys(Anim anim, boolean lead) {
		return switch (anim) {
			case SWING -> lead ? SWING : SWING_OTHER;
			case RETURN -> lead ? RETURN : SWING_OTHER;
			case DASH -> lead ? DASH : DASH_OTHER;
			case OVERLOAD -> OVERLOAD;
			case RETRACT -> RETRACT;
			case NONE -> null;
		};
	}

	/**
	 * 오른팔 기준 자세 행렬(3x4, 행 우선). GauntletMesh 의 픽셀 좌표를 카메라 좌표로 옮긴다.
	 *
	 * @param ready 전개 상태의 대기 자세로 갈 비율 (0~1)
	 */
	public static float[] matrix(Anim anim, boolean lead, float p, float ready, boolean other) {
		float[] v = new float[9];
		float[][] keys = keys(anim, lead);
		if (keys == null) {
			for (int i = 0; i < 9; i++) {
				v[i] = REST[i + 1] + (READY[i + 1] - REST[i + 1]) * ready;
			}
		} else {
			sample(keys, p, v);
		}
		if (other && anim == Anim.OVERLOAD) {
			// 겹친 두 팔이 서로 파고들지 않게 한쪽을 조금 앞·위로
			float w = Math.max(0, 1 - Math.abs(p - 0.21f) / 0.13f);
			v[2] -= 0.13f * w;
			v[5] -= 0.13f * w;
			v[1] += 0.07f * w;
		}
		return build(v);
	}

	/** 비균일 캣멀롬. 가운데 키를 멈추지 않고 지나간다. */
	private static void sample(float[][] k, float p, float[] out) {
		int n = k.length, i = 0;
		while (i < n - 2 && p > time(k, i + 1)) {
			i++;
		}
		float t0 = time(k, i), t1 = time(k, i + 1), f = Math.max(0, Math.min(1, (p - t0) / (t1 - t0)));
		float f2 = f * f, f3 = f2 * f;
		for (int c = 0; c < 9; c++) {
			float a = k[i][c + 1], b = k[i + 1][c + 1];
			float ma = i == 0 ? 0 : (b - k[i - 1][c + 1]) / (t1 - time(k, i - 1)) * (t1 - t0);
			float mb = i + 2 >= n ? 0 : (k[i + 2][c + 1] - a) / (time(k, i + 2) - t0) * (t1 - t0);
			// 방향이 바뀌는 곳에서 지나치지 않게 한다
			if (i > 0 && (b - a) * (a - k[i - 1][c + 1]) <= 0) {
				ma = 0;
			}
			if (i + 2 < n && (k[i + 2][c + 1] - b) * (b - a) <= 0) {
				mb = 0;
			}
			out[c] = (2 * f3 - 3 * f2 + 1) * a + (f3 - 2 * f2 + f) * ma + (-2 * f3 + 3 * f2) * b + (f3 - f2) * mb;
		}
	}

	private static float time(float[][] k, int i) {
		return i == k.length - 1 ? 1f : k[i][0];
	}

	private static float[] build(float[] v) {
		float s = 0.05f;
		// y = 팔꿈치 → 주먹, -z = 손등 방향, x = y × z (오른팔의 바깥이 -x 가 되도록)
		float[] y = norm(v[0] - v[3], v[1] - v[4], v[2] - v[5]);
		float d = v[6] * y[0] + v[7] * y[1] + v[8] * y[2];
		float[] up = norm(v[6] - y[0] * d, v[7] - y[1] * d, v[8] - y[2] * d);
		float[] z = {-up[0], -up[1], -up[2]};
		float[] x = {y[1] * z[2] - y[2] * z[1], y[2] * z[0] - y[0] * z[2], y[0] * z[1] - y[1] * z[0]};
		float[] m = new float[12];
		for (int r = 0; r < 3; r++) {
			m[r * 4] = x[r] * s;
			m[r * 4 + 1] = y[r] * s;
			m[r * 4 + 2] = z[r] * s;
			// 팔 좌표 y=10 (주먹 앞면)이 주먹 위치에 온다
			m[r * 4 + 3] = v[r] - y[r] * s * 10f;
		}
		return m;
	}

	private static float[] norm(float x, float y, float z) {
		float l = (float) Math.sqrt(x * x + y * y + z * z);
		return new float[] {x / l, y / l, z / l};
	}

	public static float[] apply(float[] m, float x, float y, float z) {
		return new float[] {m[0] * x + m[1] * y + m[2] * z + m[3], m[4] * x + m[5] * y + m[6] * z + m[7], m[8] * x + m[9] * y + m[10] * z + m[11]};
	}
}
