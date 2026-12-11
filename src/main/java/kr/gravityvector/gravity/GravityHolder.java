package kr.gravityvector.gravity;

import net.minecraft.util.math.Direction;

/** PlayerEntityMixin 이 구현: 플레이어마다 중력 방향 (양쪽 사이드 공통). */
public interface GravityHolder {
	Direction gravityvector$getGravity();

	void gravityvector$setGravity(Direction dir);

	/** 사용자 정의 점프 재사용 대기 (바닐라 jumpingCooldown 대신). */
	int gravityvector$jumpCooldown();

	void gravityvector$setJumpCooldown(int ticks);
}
