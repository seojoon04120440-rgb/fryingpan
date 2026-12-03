package kr.soundwave.client;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 기타 모델 좌표(gen_guitar.py: X 너비, Y 길이(+Y 헤드), Z 두께(+Z 앞면), 1칸 = 1/16)를
 * 몸이나 카메라 공간으로 옮기는 계산. 값은 tools/layout.py, tools/fp_layout.py 와 같다.
 */
final class GuitarPose {
	/** 기타 뒷면의 두 픽업 사이: 몸에 닿는 기준점 */
	static final Vector3f ANCHOR = new Vector3f(8.0F, -7.0F, 7.0F);

	// 3인칭 (플레이어 모델 공간, 픽셀: +X 플레이어 왼쪽, +Y 아래, -Z 앞)
	static final float WORN_THETA = 27.0F;   // 넥이 수평에서 올라간 각도
	static final float WORN_SCALE = 0.5F;    // 모델 1칸 → 0.5픽셀 (기타 길이 약 1.5블록)
	static final Vector3f WORN_AT = new Vector3f(-1.2F, 11.6F, -2.35F);
	static final Vector3f BACK_AT = new Vector3f(-1.0F, 8.5F, 2.3F);
	/** 스트랩 버튼 (기타 모델 좌표): 저음 쪽 뿔 끝, 바디 아래 끝 */
	static final Vector3f HORN_BUTTON = new Vector3f(2.95F, 4.95F, 8.1F);
	static final Vector3f TAIL_BUTTON = new Vector3f(7.9F, -17.7F, 8.1F);
	/** 모델 파일은 설계 좌표를 (8,8,8) 중심으로 0.8배 줄여 담았다 (gen_guitar.MODEL_SHRINK). */
	static final float MODEL_SHRINK = 0.8F;

	private GuitarPose() {
	}

	/**
	 * 지금 원점에 기준점(ANCHOR)이 오고, 설계 좌표 1칸이 designScale 픽셀(1/16 블록)이 되도록
	 * 아이템 모델(NONE: 모델 좌표 u → (u-8)/16 블록)을 놓는다.
	 */
	static void placeModel(net.minecraft.client.util.math.MatrixStack matrices, float designScale) {
		placeModel(matrices, designScale, ANCHOR);
	}

	static void placeModel(net.minecraft.client.util.math.MatrixStack matrices, float designScale, Vector3f anchor) {
		float k = designScale / MODEL_SHRINK;
		matrices.scale(k, k, k);
		matrices.translate(-(anchor.x - 8.0F) * MODEL_SHRINK / 16.0F, -(anchor.y - 8.0F) * MODEL_SHRINK / 16.0F,
				-(anchor.z - 8.0F) * MODEL_SHRINK / 16.0F);
	}

	// 긱백 (tools/gen_bag.py): 아래쪽 등판 가운데가 등에 닿고, 위로 갈수록 10도 뒤로 기운다 (큰 머리에 걸리지 않게).
	static final Vector3f BAG_ANCHOR = new Vector3f(8.0F, -19.5F, 5.6F);
	static final Vector3f BAG_AT = new Vector3f(0.0F, 14.3F, 2.2F);
	static final float BAG_SCALE = 0.4F;

	static Vector3f[] bagAxes() {
		float c = (float) Math.cos(Math.toRadians(10.0));
		float s = (float) Math.sin(Math.toRadians(10.0));
		return new Vector3f[] {new Vector3f(-1.0F, 0.0F, 0.0F), new Vector3f(0.0F, -c, s), new Vector3f(0.0F, s, c)};
	}

	/** 열 벡터 세 개(모델 X, Y, Z 가 가는 곳)로 회전을 만든다. */
	static Quaternionf rotation(Vector3f x, Vector3f y, Vector3f z) {
		return new Quaternionf().setFromNormalized(new Matrix3f(x.x, x.y, x.z, y.x, y.y, y.z, z.x, z.y, z.z));
	}

	static Vector3f[] wornAxes() {
		float c = (float) Math.cos(Math.toRadians(WORN_THETA));
		float s = (float) Math.sin(Math.toRadians(WORN_THETA));
		return new Vector3f[] {new Vector3f(s, c, 0.0F), new Vector3f(c, -s, 0.0F), new Vector3f(0.0F, 0.0F, -1.0F)};
	}

	/** 등에 비스듬히 멘 모습: 헤드가 왼쪽 어깨 위로, 앞면(줄)은 바깥(뒤)을 향한다. */
	static Vector3f[] backAxes() {
		float c = (float) Math.cos(Math.toRadians(63.0));
		float s = (float) Math.sin(Math.toRadians(63.0));
		Vector3f y = new Vector3f(c, -s, 0.0F);
		Vector3f z = new Vector3f(0.0F, 0.0F, 1.0F);
		return new Vector3f[] {new Vector3f(y).cross(z), y, z};
	}

	/** 3인칭 기타 위의 한 점 → 몸 공간 (픽셀) */
	static Vector3f worn(Vector3f local) {
		return worn(local, null);
	}

	/** pose = {들기(px), 굴리기(도), 돌리기(도)} 로 움직인 기타 위의 한 점. null 이면 평소 자세 */
	static Vector3f worn(Vector3f local, float[] pose) {
		Vector3f[] axes = pose == null ? wornAxes() : inspectAxes(pose);
		Vector3f d = new Vector3f(local).sub(ANCHOR).mul(WORN_SCALE);
		return wornAt(pose)
				.add(new Vector3f(axes[0]).mul(d.x))
				.add(new Vector3f(axes[1]).mul(d.y))
				.add(new Vector3f(axes[2]).mul(d.z));
	}

	static Vector3f wornAt(float[] pose) {
		return new Vector3f(WORN_AT).add(0.0F, pose == null ? 0.0F : -pose[0], 0.0F);
	}

	// ---------------------------------------------------------------- 자세히 보기 (tools/gen_anims.py INSPECT_KEYS 와 같다)
	/** {틱, 들기(px), 굴리기(넥 축, 앞면을 내 눈 쪽으로), 돌리기(세로축, 헤드를 앞으로)} */
	static final float[][] INSPECT_KEYS = {{0, 0, 0, 0}, {8, 2.0F, 40, 0}, {16, 2.5F, 35, 20}, {24, 2.0F, 20, 32},
			{40, 2.2F, 22, 34}, {56, 2.0F, 20, 32}, {62, 0, 0, 0}, {80, 0, 0, 0}};
	/** 1인칭: {틱, dx, dy, dz(블록), rx, ry, rz(도)} 기타를 눈앞으로 들어 올려 바디 → 넥 → 헤드 순으로 본다. */
	static final float[][] FP_INSPECT_KEYS = {{0, 0, 0, 0, 0, 0, 0}, {8, 0.05F, 0.28F, 0.05F, 20, 0, -5},
			{16, 0.15F, 0.33F, -0.15F, 25, 0, -8}, {24, 0.2F, 0.36F, -0.4F, 25, 5, -5}, {56, 0.2F, 0.36F, -0.4F, 25, 5, -5},
			{62, 0, 0, 0, 0, 0, 0}, {80, 0, 0, 0, 0, 0, 0}};

	/** 키프레임 사이를 부드럽게 (0번 칸은 틱) */
	static float[] sample(float[][] keys, float tick) {
		float[] out = new float[keys[0].length - 1];
		for (int i = 0; i < keys.length - 1; i++) {
			float[] a = keys[i];
			float[] b = keys[i + 1];
			if (tick <= b[0] || i == keys.length - 2) {
				float f = Math.max(0.0F, Math.min(1.0F, (tick - a[0]) / Math.max(1.0E-4F, b[0] - a[0])));
				f = f * f * (3.0F - 2.0F * f);
				for (int k = 0; k < out.length; k++) {
					out[k] = a[k + 1] + (b[k + 1] - a[k + 1]) * f;
				}
				return out;
			}
		}
		return out;
	}

	/** 자세히 보기 중인 기타의 축: 넥 축으로 굴리고(-tilt), 몸의 세로축으로 돌린다(spin). */
	static Vector3f[] inspectAxes(float[] pose) {
		Vector3f[] axes = wornAxes();
		float a = (float) Math.toRadians(-pose[1]);
		float c = (float) Math.cos(a);
		float s = (float) Math.sin(a);
		// 기타 자체 축으로 굴리기: 새 X = X·cos - Z·sin, 새 Z = X·sin + Z·cos (Y 그대로)
		Vector3f x = new Vector3f(axes[0]).mul(c).sub(new Vector3f(axes[2]).mul(s));
		Vector3f z = new Vector3f(axes[0]).mul(s).add(new Vector3f(axes[2]).mul(c));
		Vector3f y = axes[1];
		org.joml.Quaternionf spin = new org.joml.Quaternionf().rotationY((float) Math.toRadians(pose[2]));
		return new Vector3f[] {spin.transform(x), spin.transform(new Vector3f(y)), spin.transform(z)};
	}

	// 1인칭 (카메라 공간, 블록: x 오른쪽, y 위, -z 앞). tools/fp_layout.py 와 같다.
	// 넥은 3인칭처럼 왼쪽 옆으로 27도 올라가고, 앞면은 내려다보는 나를 향해 젖혀 있다.
	// 화면 아래에 넥과 손만 조금 보이고, 고개를 숙이면 기타가 따라 올라온다 (PITCH_FOLLOW).
	static final Vector3f FP_AT = new Vector3f(0.32F, -0.66F, -0.72F);
	static final float FP_SCALE = 0.5F / 16.0F;
	static final float FP_FACE_TILT = 105.0F;
	static final float PITCH_FOLLOW = 0.55F;
	static final Vector3f R_SHOULDER = new Vector3f(0.40F, -0.95F, 0.22F);
	static final Vector3f L_SHOULDER = new Vector3f(-0.40F, -0.95F, 0.22F);

	static Vector3f[] firstPersonAxes(float sway) {
		float t = (float) Math.toRadians(WORN_THETA + sway);
		Vector3f neck = new Vector3f((float) -Math.cos(t), (float) Math.sin(t), -0.12F).normalize();
		float a = (float) Math.toRadians(FP_FACE_TILT);
		Vector3f face = new Vector3f(0.0F, (float) Math.sin(a), (float) -Math.cos(a));
		face.sub(new Vector3f(neck).mul(face.dot(neck))).normalize();
		Vector3f x = new Vector3f(neck).cross(face);
		return new Vector3f[] {x, neck, face};
	}

	static Vector3f firstPerson(Vector3f[] axes, Vector3f at, Vector3f local) {
		Vector3f d = new Vector3f(local).sub(ANCHOR).mul(FP_SCALE);
		return new Vector3f(at)
				.add(new Vector3f(axes[0]).mul(d.x))
				.add(new Vector3f(axes[1]).mul(d.y))
				.add(new Vector3f(axes[2]).mul(d.z));
	}
}
