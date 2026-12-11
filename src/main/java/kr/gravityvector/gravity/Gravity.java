package kr.gravityvector.gravity;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Direction;

/** 엔티티의 중력 방향 조회 (플레이어만 바뀔 수 있음, 나머지는 항상 아래). */
public final class Gravity {
	private Gravity() {
	}

	public static Direction of(Entity e) {
		return e instanceof GravityHolder h ? h.gravityvector$getGravity() : Direction.DOWN;
	}

	public static boolean isShifted(Entity e) {
		return of(e) != Direction.DOWN;
	}
}
