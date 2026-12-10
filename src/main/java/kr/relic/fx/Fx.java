package kr.relic.fx;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import kr.relic.fx.Phantoms.Ghost;
import kr.relic.fx.Phantoms.Kind;
import kr.relic.net.RelicNet;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * 자주 쓰는 연출 묶음 (환영 + 화면 효과). 기술 코드는 이 함수들만 부른다.
 * 회전은 마인크래프트 좌표 (x 동, y 위, z 남, yaw 0 = 남쪽).
 */
public final class Fx {
	private static final float PI = (float) Math.PI;

	private Fx() {
	}

	/** yaw(도) 방향을 앞으로 삼아, 모양을 바닥에 눕힌 회전. tilt(도)는 앞 축을 중심으로 기울임 (사선 베기) */
	public static Quaternionf flat(float yawDeg, float tiltDeg) {
		return new Quaternionf().rotationY(PI - yawDeg * MathHelper.RADIANS_PER_DEGREE)
				.rotateZ(tiltDeg * MathHelper.RADIANS_PER_DEGREE).rotateX(-PI / 2);
	}

	/** 모양의 +Y(위쪽)가 dir 을 향하게 세운 회전 (칼날 잔상) */
	public static Quaternionf pointing(Vec3d dir) {
		return new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f((float) dir.x, (float) dir.y, (float) dir.z));
	}

	/** 모양의 면(법선 +Z)이 dir 을 향하게 (방패처럼 앞을 막는 고리) */
	public static Quaternionf facing(Vec3d dir) {
		return new Quaternionf().rotationTo(new Vector3f(0, 0, 1), new Vector3f((float) dir.x, (float) dir.y, (float) dir.z));
	}

	/** 수평 방향 yaw(도) 로 뻗는 세로 띠 (잔광) */
	public static Quaternionf along(float yawDeg) {
		return new Quaternionf().rotationY(-(yawDeg + 90.0F) * MathHelper.RADIANS_PER_DEGREE);
	}

	public static float yawOf(Vec3d dir) {
		return (float) (MathHelper.atan2(-dir.x, dir.z) * MathHelper.DEGREES_PER_RADIAN);
	}

	// ───────────────────────── 모양

	/** 초승달 참격: origin 에서 dir 로 move 블록 밀려나며 커진다 */
	public static Ghost slash(ServerWorld world, Vec3d origin, Vec3d dir, int color, float size, float tilt, int life, double move) {
		Vec3d flatDir = new Vec3d(dir.x, 0, dir.z).lengthSquared() < 1.0E-4 ? new Vec3d(0, 0, 1) : new Vec3d(dir.x, 0, dir.z).normalize();
		Ghost g = Phantoms.spawn(world, Kind.CRESCENT, color, origin, flat(yawOf(flatDir), tilt), size, life, false);
		g.grow = 1.25F;
		g.fade = 2;
		if (move != 0) {
			g.step = ghost -> ghost.pos = origin.add(flatDir.multiply(move * ghost.progress()));
		}
		return g;
	}

	/** 바닥에 퍼지는 충격파 고리 */
	public static Ghost shockwave(ServerWorld world, Vec3d center, int color, float from, float to, int life) {
		Ghost g = Phantoms.spawn(world, Kind.RING, color, center.add(0, 0.08, 0), new Quaternionf().rotationX(-PI / 2), from, life,
				false);
		g.grow = to / Math.max(0.01F, from);
		g.fade = 2;
		return g;
	}

	/** 카메라를 향한 빛 덩어리 */
	public static Ghost glow(ServerWorld world, Vec3d pos, int color, float size, int life) {
		Ghost g = Phantoms.spawn(world, Kind.GLOW, color, pos, new Quaternionf(), size, life, true);
		g.fade = 2;
		return g;
	}

	public static Ghost spark(ServerWorld world, Vec3d pos, int color, float size, int life) {
		Ghost g = Phantoms.spawn(world, Kind.SPARK, color, pos, new Quaternionf(), size, life, true);
		g.grow = 1.6F;
		g.fade = 1;
		return g;
	}

	/** 잔광 띠: from → to 사이를 덮는 늘어진 빛 */
	public static Ghost streak(ServerWorld world, Vec3d from, Vec3d to, int color, float width, int life) {
		Vec3d d = to.subtract(from);
		float len = (float) Math.max(0.3, d.length());
		Ghost g = Phantoms.spawn(world, Kind.STREAK, color, from.add(d.multiply(0.5)), along(yawOf(d)), width, life, false);
		g.sx = len / width;
		g.fade = 1;
		return g;
	}

	/** 칼날 잔상 (dir 방향으로 선 칼) */
	public static Ghost blade(ServerWorld world, Vec3d pos, Vec3d dir, int color, float size, int life) {
		Ghost g = Phantoms.spawn(world, Kind.BLADE, color, pos, pointing(dir), size, life, false);
		g.fade = 2;
		return g;
	}

	/** 바닥에 누운 고리(시계·룬)가 spin 바퀴 돈다 */
	public static Ghost circle(ServerWorld world, Kind kind, Vec3d center, int color, float size, int life, float spin) {
		Ghost g = Phantoms.spawn(world, kind, color, center.add(0, 0.06, 0), new Quaternionf().rotationX(-PI / 2), size, life, false);
		g.fade = 5;
		g.step = ghost -> ghost.rot = new Quaternionf().rotationX(-PI / 2).rotateZ(spin * 2 * PI * ghost.progress());
		return g;
	}

	// ───────────────────────── 화면

	public static void screen(ServerPlayerEntity player, int kind, int color, int ticks) {
		RelicNet.send(player, new RelicNet.ScreenFxPayload(kind, color, ticks));
	}
}
