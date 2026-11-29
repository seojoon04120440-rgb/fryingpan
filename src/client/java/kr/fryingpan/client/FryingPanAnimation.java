package kr.fryingpan.client;

/** 프라이팬 내려찍기와 밀대 밀기 키프레임. 첫 칸은 진행도(0~1)이고, 숫자를 바꾸면 모션이 바뀐다. */
public final class FryingPanAnimation {
	/** 1인칭: 진행도, 이동 x/y/z, 회전 x/y/z(도) */
	public static final float[][] FIRST_PERSON = {
			{0F, 0F, 0F, 0F, 0F, 0F, 0F},
			{0.3F, -0.14F, 0.3F, -0.08F, 32F, 6F, 4F},
			{0.52F, -0.34F, 0.04F, -0.12F, -66F, 14F, 10F},
			{0.66F, -0.34F, -0.02F, -0.12F, -74F, 14F, 10F},
			{1F, 0F, 0F, 0F, 0F, 0F, 0F}
	};

	/** 3인칭 오른팔: 진행도, 적용 비율, pitch, yaw, roll(라디안), 왼팔 pitch */
	public static final float[][] THIRD_PERSON = {
			{0F, 0F, -0.314F, 0F, 0F, 0F},
			{0.3F, 1F, -3.05F, -0.12F, 0.08F, -0.35F},
			{0.52F, 1F, -0.45F, -0.18F, 0F, 0.35F},
			{0.66F, 1F, 0.08F, -0.18F, 0F, 0.35F},
			{1F, 0F, -0.314F, 0F, 0F, 0F}
	};

	/** 밀대 1인칭: 진행도, 눕히는 비율, 밀대 중심의 화면 위치 x/y/z */
	public static final float[][] PIN_FIRST_PERSON = {
			{0.0F, 0.0F, 0.0F, 0.0F, 0.0F},
			{0.25F, 1.0F, 0.0F, -0.28F, -0.8F},
			{0.55F, 1.0F, 0.0F, -0.5F, -1.35F},
			{0.68F, 1.0F, 0.0F, -0.52F, -1.4F},
			{1.0F, 0.0F, 0.0F, 0.0F, 0.0F}
	};

	/** 밀대 3인칭 양팔: 진행도, 적용 비율, pitch, 안쪽으로 모으는 yaw */
	public static final float[][] PIN_THIRD_PERSON = {
			{0.0F, 0.0F, -0.314F, 0.0F},
			{0.25F, 1.0F, -1.9F, 0.12F},
			{0.55F, 1.0F, -0.85F, 0.12F},
			{0.68F, 1.0F, -0.7F, 0.12F},
			{1.0F, 0.0F, -0.314F, 0.0F}
	};

	private FryingPanAnimation() {
	}

	/** progress 위치의 값을 부드럽게 보간해서 돌려준다. (0번 칸은 진행도라서 제외) */
	public static float[] sample(float[][] frames, float progress) {
		int next = 1;
		while (next < frames.length - 1 && progress > frames[next][0]) {
			next++;
		}
		float[] from = frames[next - 1];
		float[] to = frames[next];
		float t = Math.max(0.0F, Math.min(1.0F, (progress - from[0]) / (to[0] - from[0])));
		t = t * t * (3.0F - 2.0F * t);
		float[] out = new float[from.length - 1];
		for (int i = 1; i < from.length; i++) {
			out[i - 1] = from[i] + (to[i] - from[i]) * t;
		}
		return out;
	}
}
