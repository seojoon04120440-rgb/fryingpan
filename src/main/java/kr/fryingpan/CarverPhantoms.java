package kr.fryingpan;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 셰프 카빙 나이프 & 연마봉의 반투명 3D 환영. 가위처럼 월드에 거대한 칼날과 연마봉이 떠서 시야 앞을 가로지른다.
 * 환영은 시선에 수직인 평면 위에서 움직인다. 모델의 가운데가 중심이고, 끝은 위(+y)를 향한다.
 */
final class CarverPhantoms {
	private static final int BLADE = 10;
	private static final int BLADE_CYAN = 11;
	private static final int STEEL = 12;
	private static final int STEEL_CYAN = 13;
	private static final int ARC = 14;
	private static final int ARC_CYAN = 15;
	/** 모델의 길이(블록). 크기 1 일 때 */
	private static final double LENGTH = 1.0;

	private CarverPhantoms() {
	}

	/** 시선에 수직인 평면의 기준 회전. 모델의 x 는 플레이어 왼쪽, y 는 위쪽이다. */
	static Quaternionf plane(PlayerEntity player) {
		return Phantoms.facing(player.getYaw()).rotateX(player.getPitch() * MathHelper.RADIANS_PER_DEGREE);
	}

	private static Vec3d world(Quaternionf plane, Vec3d center, double x, double y) {
		Vector3f v = plane.transform(new Vector3f((float) x, (float) y, 0.0F));
		return center.add(v.x, v.y, v.z);
	}

	/** 평면 위 (dx, dy) 방향으로 끝이 향하게 한 회전 */
	private static Quaternionf aim(Quaternionf plane, double dx, double dy) {
		return new Quaternionf(plane).rotateZ((float) Math.atan2(-dx, dy));
	}

	/**
	 * 칼(또는 연마봉) 환영이 눈앞 평면의 한 선을 따라 쓸고 지나가며, 그 자리에 초승달 베기 자국이 남는다.
	 * w, h 는 평면 위에서 시작에서 끝까지의 절반 이동량(블록)이다.
	 */
	static void slash(ServerWorld world, PlayerEntity player, boolean steel, boolean honed, double dist, double w, double h,
			float size, int life) {
		Quaternionf plane = plane(player);
		Vec3d center = player.getEyePos().add(player.getRotationVector().multiply(dist)).add(0.0, -0.2, 0.0);
		int body = steel ? (honed ? STEEL_CYAN : STEEL) : (honed ? BLADE_CYAN : BLADE);
		int sweep = Math.max(2, life - 2);
		Phantoms.spawn(world, FryingPanMod.CHEF_CARVER, body, world(plane, center, -w, -h), aim(plane, w, h), size, life, ghost -> {
			double t = Math.min(1.0, ghost.age / (double) sweep);
			double eased = 1.0 - (1.0 - t) * (1.0 - t);
			ghost.pos = world(plane, center, -w + 2.0 * w * eased, -h + 2.0 * h * eased);
		});
		Quaternionf chord = new Quaternionf(plane).rotateZ((float) (w < 0.0 ? Math.atan2(-h, -w) : Math.atan2(h, w)));
		Phantoms.spawn(world, FryingPanMod.CHEF_CARVER, honed ? ARC_CYAN : ARC, center, chord, size * 1.5F, life, ghost -> {
		});
	}

	/** 연마: 칼 환영이 앞에 서고, 연마봉 환영이 칼날 위를 두 번 오르내린다. */
	static void hone(ServerWorld world, PlayerEntity player) {
		Quaternionf plane = plane(player);
		Vec3d center = player.getEyePos().add(player.getRotationVector().multiply(1.9)).add(0.0, -0.3, 0.0);
		int life = 18;
		Phantoms.spawn(world, FryingPanMod.CHEF_CARVER, BLADE_CYAN, center, new Quaternionf(plane).rotateZ((float) Math.toRadians(-30.0)),
				1.7F, life, null);
		Quaternionf rodAim = new Quaternionf(plane).rotateZ((float) Math.toRadians(34.0));
		Phantoms.spawn(world, FryingPanMod.CHEF_CARVER, STEEL, center, rodAim, 1.7F, life, ghost -> {
			double stroke = Math.sin(ghost.age * 0.9) * 0.55;
			Vector3f along = new Quaternionf(plane).rotateZ((float) Math.toRadians(-30.0)).transform(new Vector3f(0.0F, 1.0F, 0.0F));
			ghost.pos = center.add(along.x * stroke, along.y * stroke, along.z * stroke).add(world(plane, Vec3d.ZERO, 0.45, 0.0));
		});
	}

	/** 마무리 X: 거대한 칼날 두 개가 엇갈려 내려 그어지고, 베기 자국이 십자로 남는다. */
	static void finish(ServerWorld world, PlayerEntity player, double dist) {
		slash(world, player, false, true, dist, 1.9, 1.5, 4.2F, 12);
		slash(world, player, true, true, dist, -1.9, 1.5, 4.2F, 12);
	}
}
