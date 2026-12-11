package kr.gravityvector.gravity;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 중력 좌표계 수학.
 * <p>
 * "로컬" 좌표계 = 중력이 -Y 인 평범한 마크 좌표계. 플레이어의 yaw/pitch 는 로컬 기준으로 해석한다.
 * {@link #frame(Direction)} 은 로컬 → 월드 회전 (로컬 아래 (0,-1,0) 를 월드 중력 방향으로 보낸다).
 */
public final class GravityMath {
	private static final Quaternionf[] FRAMES = new Quaternionf[6];

	static {
		float h = MathHelper.HALF_PI;
		FRAMES[Direction.DOWN.ordinal()] = new Quaternionf();
		FRAMES[Direction.UP.ordinal()] = new Quaternionf().rotateZ(MathHelper.PI);
		FRAMES[Direction.EAST.ordinal()] = new Quaternionf().rotateZ(h);   // (0,-1,0) → (+1,0,0)
		FRAMES[Direction.WEST.ordinal()] = new Quaternionf().rotateZ(-h);  // (0,-1,0) → (-1,0,0)
		FRAMES[Direction.SOUTH.ordinal()] = new Quaternionf().rotateX(-h); // (0,-1,0) → (0,0,+1)
		FRAMES[Direction.NORTH.ordinal()] = new Quaternionf().rotateX(h);  // (0,-1,0) → (0,0,-1)
	}

	private GravityMath() {
	}

	/** 로컬 → 월드 회전 (복사본). */
	public static Quaternionf frame(Direction gravity) {
		return new Quaternionf(FRAMES[gravity.ordinal()]);
	}

	public static Vec3d toWorld(Direction gravity, Vec3d local) {
		if (gravity == Direction.DOWN) return local;
		return rotate(FRAMES[gravity.ordinal()], local);
	}

	public static Vec3d toLocal(Direction gravity, Vec3d world) {
		if (gravity == Direction.DOWN) return world;
		return rotate(new Quaternionf(FRAMES[gravity.ordinal()]).conjugate(), world);
	}

	public static Vec3d rotate(Quaternionf q, Vec3d v) {
		Vector3f f = q.transform(new Vector3f((float) v.x, (float) v.y, (float) v.z));
		return new Vec3d(f.x, f.y, f.z);
	}

	/** 중력 방향 단위 벡터. */
	public static Vec3d down(Direction gravity) {
		return Vec3d.of(gravity.getVector());
	}

	/**
	 * 발이 닿는 면의 중심 (엔티티 위치 기준 오프셋). 히트박스는 세워진 그대로이므로
	 * 중력 쪽 면의 한가운데가 "발바닥" 이 된다. down 은 단위 벡터(보간 중엔 축 사이일 수 있음).
	 */
	public static Vec3d feetOffset(Entity e, Vec3d down) {
		double halfW = e.getWidth() * 0.5;
		double halfH = e.getHeight() * 0.5;
		double ay = Math.abs(down.y);
		double ext = ay * halfH + (1 - ay) * halfW;
		return new Vec3d(0, halfH, 0).add(down.multiply(ext));
	}

	/** 눈 위치 (엔티티 위치 기준 오프셋). */
	public static Vec3d eyeOffset(Entity e, Vec3d down, float eyeHeight) {
		return feetOffset(e, down).subtract(down.multiply(eyeHeight));
	}

	// ---- yaw/pitch ↔ 시선 벡터 (바닐라 Entity#getRotationVector 와 같은 규칙) ----

	public static Vec3d lookVector(float pitch, float yaw) {
		float f = pitch * MathHelper.RADIANS_PER_DEGREE;
		float g = -yaw * MathHelper.RADIANS_PER_DEGREE;
		float h = MathHelper.cos(g);
		float i = MathHelper.sin(g);
		float j = MathHelper.cos(f);
		float k = MathHelper.sin(f);
		return new Vec3d(i * j, -k, h * j);
	}

	public static float pitchOf(Vec3d look) {
		return (float) (-Math.asin(MathHelper.clamp(look.y, -1.0, 1.0)) * MathHelper.DEGREES_PER_RADIAN);
	}

	public static float yawOf(Vec3d look) {
		return (float) (Math.atan2(-look.x, look.z) * MathHelper.DEGREES_PER_RADIAN);
	}
}
