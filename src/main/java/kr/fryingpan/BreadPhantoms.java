package kr.fryingpan;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 톱니 빵칼의 반투명 3D 환영. 거대한 톱니 칼날이 눈앞 평면을 길게 쓸고 지나가며 초승달 자국을 남긴다.
 * 모델은 가운데가 중심이고 끝이 위(+y)를 향한다.
 */
final class BreadPhantoms {
	private static final int BLADE = 10;
	private static final int BLADE_GOLD = 11;
	private static final int ARC = 12;
	private static final int ARC_GOLD = 13;

	private BreadPhantoms() {
	}

	private static Vec3d at(Quaternionf plane, Vec3d center, double x, double y) {
		Vector3f v = plane.transform(new Vector3f((float) x, (float) y, 0.0F));
		return center.add(v.x, v.y, v.z);
	}

	private static Quaternionf aim(Quaternionf plane, double dx, double dy) {
		return new Quaternionf(plane).rotateZ((float) Math.atan2(-dx, dy));
	}

	/** 칼날 환영이 (-w,-h) 에서 (w,h) 로 쓸고 지나가고, 그 자리에 초승달 자국이 남는다. */
	static void slash(ServerWorld world, PlayerEntity player, boolean gold, double dist, double w, double h, float size,
			int life) {
		Quaternionf plane = CarverPhantoms.plane(player);
		Vec3d center = player.getEyePos().add(player.getRotationVector().multiply(dist)).add(0.0, -0.2, 0.0);
		int sweep = Math.max(2, life - 2);
		Phantoms.spawn(world, FryingPanMod.BREAD_KNIFE, gold ? BLADE_GOLD : BLADE, at(plane, center, -w, -h), aim(plane, w, h),
				size, life, ghost -> {
					double t = Math.min(1.0, ghost.age / (double) sweep);
					double eased = 1.0 - (1.0 - t) * (1.0 - t);
					ghost.pos = at(plane, center, -w + 2.0 * w * eased, -h + 2.0 * h * eased);
				});
		Quaternionf chord = new Quaternionf(plane).rotateZ((float) (w < 0.0 ? Math.atan2(-h, -w) : Math.atan2(h, w)));
		Phantoms.spawn(world, FryingPanMod.BREAD_KNIFE, gold ? ARC_GOLD : ARC, center, chord, size * 1.5F, life, null);
	}

	/** 톱질: 눕힌 칼날 환영이 자기 길이 방향으로 빠르게 왕복하며 앞으로 파고든다. */
	static void saw(ServerWorld world, PlayerEntity player) {
		Quaternionf plane = CarverPhantoms.plane(player);
		Vec3d look = player.getRotationVector();
		Vec3d start = player.getEyePos().add(look.multiply(1.8)).add(0.0, -0.3, 0.0);
		int life = 12;
		Quaternionf lying = aim(plane, 1.0, 0.0);
		Phantoms.spawn(world, FryingPanMod.BREAD_KNIFE, BLADE, start, lying, 2.4F, life, ghost -> {
			double stroke = Math.sin(ghost.age * 1.7) * 0.9;
			Vec3d center = start.add(look.multiply(0.12 * ghost.age));
			ghost.pos = at(plane, center, stroke, 0.0);
		});
		Phantoms.spawn(world, FryingPanMod.BREAD_KNIFE, ARC_GOLD, start.add(look.multiply(0.5)), new Quaternionf(plane), 2.6F, life, null);
	}

	/** 마무리: 굵은 칼날 환영이 가로·세로·양 대각선으로 겹겹이 지나간다. */
	static void finish(ServerWorld world, PlayerEntity player, double dist) {
		slash(world, player, true, dist, 2.6, 0.0, 4.4F, 12);
		slash(world, player, true, dist, 0.0, -1.9, 4.4F, 12);
		slash(world, player, false, dist, 2.0, -1.5, 4.0F, 12);
		slash(world, player, false, dist, -2.0, -1.5, 4.0F, 12);
	}
}
