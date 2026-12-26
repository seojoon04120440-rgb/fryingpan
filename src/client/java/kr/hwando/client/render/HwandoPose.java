package kr.hwando.client.render;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 1인칭에서 환도와 칼집이 놓이는 자리. 마인크래프트 클래스를 쓰지 않아 tools/Preview.java 에서도 그대로 쓴다.
 *
 * <p>좌표는 카메라 기준 블록 단위: +X 오른쪽, +Y 위, -Z 앞. 왼손잡이는 부르는 쪽에서 좌우를 뒤집는다.
 */
public final class HwandoPose {
	/** 메시 픽셀 → 블록. */
	public static final float SCALE = 1.0F / 16.0F;

	/** 1인칭 팔 크기. */
	private static final float ARM_SCALE = 0.62F;

	/** 납도할 때 칼이 칼집에 들어가 박히는 경로 위치(이 값 이하에서 칼날이 칼집 안을 지난다). */
	public static final float SLIDE_END = 0.5F;

	/** 칼집에 꽂혀 화면 오른쪽 아래에서 대기. */
	private static final Key SHEATHED = key(0.60F, -0.60F, -0.98F, -0.66F, -0.17F, -0.50F, 0.10F, -0.95F, 0.18F);
	/** 칼날이 칼집에서 다 빠져나온 순간. 방향은 꽂혀 있을 때와 같다. */
	private static final Key UNSHEATHED = slideOut(SHEATHED, 0.98F);
	/** 정면 자세. */
	private static final Key READY = key(0.45F, -0.46F, -0.86F, -0.36F, 0.86F, -0.36F, -0.93F, -0.20F, -0.12F);
	/** 칼날을 비스듬히 세워 막는 자세. */
	private static final Key GUARD = key(0.52F, -0.35F, -0.84F, -0.76F, 0.64F, -0.10F, -0.62F, -0.70F, 0.06F);
	/** 막았을 때 밀리는 자리. */
	private static final Key GUARD_HIT = key(0.55F, -0.42F, -0.66F, -0.68F, 0.72F, 0.10F, -0.70F, -0.66F, 0.10F);
	/** 탈진: 칼끝이 처진다. */
	private static final Key TIRED = key(0.46F, -0.55F, -0.86F, -0.50F, 0.30F, -0.80F, -0.35F, -0.90F, -0.10F);

	/** 베기 넷. 0~2 는 번갈아 쓰고 3 은 발도와 이어지는 베기. */
	private static final Slash[] SLASHES = {
			// 우상단 → 좌하단 사선
			new Slash(new float[]{0.0F, 1.6F, 2.9F, 4.4F, 6.2F, 10.0F},
					READY,
					key(0.56F, -0.18F, -0.74F, 0.34F, 0.90F, 0.20F, -0.55F, 0.35F, -0.75F),
					key(0.22F, -0.20F, -0.92F, -0.18F, 0.52F, -0.84F, -0.72F, -0.62F, -0.24F),
					key(-0.22F, -0.44F, -0.86F, -0.86F, -0.22F, -0.46F, -0.28F, -0.86F, 0.40F),
					key(-0.32F, -0.56F, -0.76F, -0.90F, -0.42F, -0.06F, -0.10F, -0.60F, 0.78F),
					READY),
			// 좌 → 우 올려 베기
			new Slash(new float[]{0.0F, 1.7F, 3.0F, 4.4F, 6.2F, 10.0F},
					READY,
					key(-0.16F, -0.42F, -0.78F, -0.92F, -0.10F, -0.30F, 0.22F, -0.46F, -0.86F),
					key(0.14F, -0.32F, -0.92F, -0.30F, 0.24F, -0.92F, 0.90F, 0.30F, -0.20F),
					key(0.48F, -0.22F, -0.80F, 0.76F, 0.52F, -0.38F, 0.44F, 0.10F, 0.88F),
					key(0.60F, -0.22F, -0.66F, 0.78F, 0.60F, 0.10F, 0.10F, 0.10F, 0.98F),
					READY),
			// 정면 내려베기
			new Slash(new float[]{0.0F, 2.0F, 3.4F, 4.7F, 6.6F, 10.5F},
					READY,
					key(0.26F, 0.06F, -0.66F, 0.06F, 0.84F, 0.52F, -0.10F, 0.50F, -0.86F),
					key(0.18F, -0.12F, -0.92F, -0.08F, 0.70F, -0.72F, -0.06F, -0.72F, -0.70F),
					key(0.14F, -0.46F, -0.92F, -0.12F, -0.12F, -0.98F, -0.06F, -0.98F, 0.12F),
					key(0.14F, -0.58F, -0.84F, -0.14F, -0.42F, -0.90F, -0.06F, -0.90F, 0.42F),
					READY),
			// 발도 베기: 칼집에서 빠져나온 자리에서 곧장 오른쪽 위로
			new Slash(new float[]{0.0F, 1.6F, 3.0F, 4.4F, 6.4F, 10.5F},
					SHEATHED,
					UNSHEATHED,
					key(0.24F, -0.30F, -0.90F, -0.42F, 0.20F, -0.88F, 0.84F, 0.42F, -0.30F),
					key(0.50F, -0.16F, -0.78F, 0.66F, 0.66F, -0.36F, 0.54F, -0.10F, 0.84F),
					key(0.60F, -0.18F, -0.66F, 0.70F, 0.70F, 0.08F, 0.20F, -0.10F, 0.97F),
					READY)
	};

	public static final int DRAW_SLASH = 3;

	/** 화면에 그릴 순간의 상태. */
	public static final class Input {
		/** 0 = 납도, 0.5 = 칼날이 막 빠져나옴, 1 = 정면 자세. */
		public float draw;
		public float guard;
		public float recoil;
		public float tired;
		/** 진행 중인 베기 번호, 없으면 -1. */
		public int slash = -1;
		/** 베기 시작부터 흐른 틱. */
		public float slashTime;
		/** 0 = 들고 있음, 1 = 화면 아래로 내림(무기를 바꿀 때). */
		public float lowered;
		/** 숨쉬기 흔들림용 시각(틱). */
		public float age;
	}

	private HwandoPose() {
	}

	/** 베기가 끝나는 시각(틱). */
	public static float slashLength(int slash) {
		float[] t = SLASHES[slash].times;
		return t[t.length - 1];
	}

	/** 칼날이 실제로 지나가는 구간인지(궤적을 그릴 때). */
	public static float slashPower(int slash, float time) {
		float[] t = SLASHES[slash].times;
		float in = clamp((time - t[1]) / 0.8F);
		float out = 1.0F - clamp((time - t[3]) / 1.4F);
		return in * out;
	}

	/** 칼의 행렬. 이 행렬에 메시 픽셀 좌표를 곱하면 카메라 좌표가 된다. */
	public static Matrix4f sword(Input in, Matrix4f out) {
		Key pose;
		if (in.slash >= 0 && in.slashTime < slashLength(in.slash)) {
			pose = SLASHES[in.slash].at(in.slashTime);
		} else {
			pose = drawPath(in.draw);
			pose = mix(pose, TIRED, ease(in.tired) * clamp(in.draw * 2.0F - 1.0F));
		}
		pose = mix(pose, GUARD, easeOut(in.guard));
		pose = mix(pose, GUARD_HIT, in.recoil * in.guard);

		// 숨쉬기: 지치면 크고 빠르게
		float breath = (float) Math.sin(in.age * (0.075F + 0.16F * in.tired)) * (0.0045F + 0.016F * in.tired);
		float drift = (float) Math.sin(in.age * 0.043F) * 0.003F;
		return place(pose, drift, breath - lower(in.lowered), out);
	}

	/**
	 * 자루를 쥔 팔의 행렬. 주먹은 자루에 붙고 팔은 화면 오른쪽 아래 어깨로 이어진다.
	 * 손가락은 없는 바닐라식 팔이다.
	 */
	public static Matrix4f arm(Matrix4f sword, Matrix4f out) {
		Vector3f fist = sword.transformPosition(new Vector3f(HwandoMesh.curve(HwandoMesh.GRIP_Y), HwandoMesh.GRIP_Y, 0.0F));
		Vector3f blade = sword.transformDirection(new Vector3f(0.0F, 1.0F, 0.0F)).normalize();
		Vector3f up = new Vector3f(0.62F + fist.x * 0.25F, -1.02F + fist.y * 0.45F, 0.10F).sub(fist);
		up.normalize();
		// 팔꿈치는 칼날과 나란해지지 않게 조금 벌린다.
		Vector3f side = new Vector3f(blade).sub(new Vector3f(up).mul(blade.dot(up)));
		if (side.lengthSquared() < 1.0E-4F) {
			side.set(1.0F, 0.0F, 0.0F);
		}
		side.normalize();
		Vector3f across = new Vector3f(up).cross(side);
		float s = ARM_SCALE / 16.0F;
		return out.set(across.x * s, across.y * s, across.z * s, 0.0F,
				up.x * s, up.y * s, up.z * s, 0.0F,
				side.x * s, side.y * s, side.z * s, 0.0F,
				fist.x, fist.y, fist.z, 1.0F);
	}

	/** 칼집의 행렬. 칼집은 칼을 뽑으면 왼쪽 아래로 빠지고, 넣을 때 올라와 칼을 받는다. */
	public static Matrix4f scabbard(Input in, Matrix4f out) {
		float s = sheathPath(in);
		float gone = smooth((s - 0.36F) / 0.58F);
		float breath = (float) Math.sin(in.age * 0.075F) * 0.0045F;
		// 칼이 박히는 순간 살짝 밀린다.
		float seat = Math.max(0.0F, 1.0F - Math.abs(s - 0.06F) / 0.06F) * 0.018F;
		place(SHEATHED, 0.0F, breath - lower(in.lowered), out);
		Matrix4f shift = new Matrix4f().translation(-0.55F * gone - seat, -0.85F * gone - seat * 0.4F, 0.10F * gone);
		return shift.mul(out, out);
	}

	/** 칼집이 화면 안에 있는지. */
	public static boolean scabbardVisible(Input in) {
		return sheathPath(in) < 0.97F;
	}

	/** 3인칭 손. 바닐라가 아이템을 그리기 직전의 좌표계(+Y 앞, +Z 위, +X 바깥)를 기준으로 한다. */
	public static Matrix4f inHand(boolean guard, Matrix4f out) {
		return at(guard ? HAND_GUARD : HAND, HwandoMesh.GRIP_Y, out);
	}

	/** 왼쪽 허리. 몸통 좌표계(+Y 아래, -Z 앞, +X 왼쪽)를 기준으로 한다. */
	public static Matrix4f onHip(Matrix4f out) {
		return at(HIP, 0.0F, out);
	}

	private static Matrix4f at(Key k, float originY, Matrix4f out) {
		float s = 0.92F * SCALE;
		return out.translationRotateScale(k.x * SCALE, k.y * SCALE, k.z * SCALE, k.q.x, k.q.y, k.q.z, k.q.w, s, s, s)
				.translate(-HwandoMesh.curve(originY), -originY, 0.0F);
	}

	private static final Key HAND = key(0.0F, -2.0F, 1.5F, 0.0F, 0.985F, 0.17F, 0.0F, 0.17F, -0.985F);
	private static final Key HAND_GUARD = guardHand();
	private static final Key HIP = key(4.8F, 11.4F, -3.5F, 0.10F, 0.34F, 0.94F, 0.0F, 0.94F, -0.34F);

	/** 방어 자세의 팔(바닐라 BLOCK: 앞으로 54도, 안쪽으로 30도)에서 칼이 몸 앞을 비스듬히 가로지르게 한다. */
	private static Key guardHand() {
		Quaternionf arm = new Quaternionf().rotationZYX(0.0F, -0.5236F, -0.9425F).invert();
		Vector3f blade = arm.transform(new Vector3f(0.74F, -0.66F, -0.12F));
		Vector3f edge = arm.transform(new Vector3f(-0.20F, -0.05F, -0.98F));
		// 팔 좌표 (x, y, z) = 손 좌표 (-x, -z, -y)
		return key(0.0F, -2.0F, 1.5F, -blade.x, -blade.z, -blade.y, -edge.x, -edge.z, -edge.y);
	}

	private static float sheathPath(Input in) {
		if (in.slash == DRAW_SLASH) {
			float t = in.slashTime;
			return t < 1.6F ? SLIDE_END * ease(t / 1.6F) : Math.min(1.0F, SLIDE_END + 0.5F * (t - 1.6F) / 2.2F);
		}
		return in.slash >= 0 ? 1.0F : in.draw;
	}

	private static Key drawPath(float draw) {
		if (draw <= SLIDE_END) {
			return mix(SHEATHED, UNSHEATHED, draw / SLIDE_END);
		}
		return mix(UNSHEATHED, READY, ease((draw - SLIDE_END) / (1.0F - SLIDE_END)));
	}

	private static float lower(float lowered) {
		return 0.95F * lowered * lowered;
	}

	private static Matrix4f place(Key k, float dx, float dy, Matrix4f out) {
		return out.translationRotateScale(k.x + dx, k.y + dy, k.z, k.q.x, k.q.y, k.q.z, k.q.w, SCALE, SCALE, SCALE)
				.translate(-HwandoMesh.curve(HwandoMesh.GRIP_Y), -HwandoMesh.GRIP_Y, 0.0F);
	}

	// ------------------------------------------------------------------ 자세와 보간

	private record Key(float x, float y, float z, Quaternionf q) {
	}

	/** 쥔 손의 자리, 칼끝 방향, 날 방향으로 자세를 정한다. */
	private static Key key(float x, float y, float z, float bx, float by, float bz, float ex, float ey, float ez) {
		Vector3f blade = new Vector3f(bx, by, bz).normalize();
		Vector3f edge = new Vector3f(ex, ey, ez);
		edge.sub(new Vector3f(blade).mul(edge.dot(blade))).normalize();
		Vector3f flat = new Vector3f(edge).cross(blade);
		Quaternionf q = new Matrix3f(edge, blade, flat).getNormalizedRotation(new Quaternionf());
		return new Key(x, y, z, q);
	}

	private static Key slideOut(Key from, float distance) {
		Vector3f back = from.q.transform(new Vector3f(0.0F, -distance, 0.0F));
		return new Key(from.x + back.x, from.y + back.y, from.z + back.z, from.q);
	}

	private static Key mix(Key a, Key b, float t) {
		if (t <= 0.0F) {
			return a;
		}
		if (t >= 1.0F) {
			return b;
		}
		return new Key(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.z + (b.z - a.z) * t,
				new Quaternionf(a.q).slerp(b.q, t));
	}

	private record Slash(float[] times, Key... keys) {
		Key at(float time) {
			int last = this.times.length - 1;
			int i = 0;
			while (i < last - 1 && time >= this.times[i + 1]) {
				i++;
			}
			float t = clamp((time - this.times[i]) / (this.times[i + 1] - this.times[i]));
			// 감았다가(감속) → 베고(등속) → 흘리고(감속) → 천천히 되돌린다.
			float e = i == 0 ? easeOut(t) : i == 1 ? t * t * (1.6F - 0.6F * t) : i == 2 ? t : i == 3 ? easeOut(t) : ease(t);
			return mix(this.keys[i], this.keys[i + 1], e);
		}
	}

	private static float clamp(float t) {
		return t < 0.0F ? 0.0F : Math.min(t, 1.0F);
	}

	private static float smooth(float t) {
		return ease(t);
	}

	private static float ease(float t) {
		float x = clamp(t);
		return x * x * (3.0F - 2.0F * x);
	}

	private static float easeOut(float t) {
		float x = 1.0F - clamp(t);
		return 1.0F - x * x * x;
	}
}
