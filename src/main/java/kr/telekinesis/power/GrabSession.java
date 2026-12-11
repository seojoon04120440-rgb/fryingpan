package kr.telekinesis.power;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

/** 모드 B: 붙잡고 있는 대상 + 시선 앵커 이력(관성 계산용). */
public final class GrabSession {
	private static final int HISTORY = 6;

	public final Entity target;
	public final GrabKind kind;
	public final double holdDistance;
	public final boolean hadNoGravity;
	public final double heaviness;
	private final Vec3d[] anchors = new Vec3d[HISTORY];
	private int count;
	private int head;
	public int ticks;

	public GrabSession(Entity target, GrabKind kind, double holdDistance) {
		this.target = target;
		this.kind = kind;
		this.holdDistance = holdDistance;
		this.hadNoGravity = target.hasNoGravity();
		this.heaviness = GrabKind.heaviness(target);
	}

	public void pushAnchor(Vec3d a) {
		head = (head + 1) % HISTORY;
		anchors[head] = a;
		if (count < HISTORY) count++;
	}

	/**
	 * 손을 휘두른 속도 = 최근 앵커의 평균 이동 속도 (블록/틱).
	 * 마지막 3틱 기준이라 "놓기 직전에 휘두른" 방향이 반영된다.
	 */
	public Vec3d anchorVelocity() {
		if (count < 2) return Vec3d.ZERO;
		int span = Math.min(3, count - 1);
		Vec3d now = anchors[head];
		Vec3d then = anchors[(head - span + HISTORY) % HISTORY];
		return now.subtract(then).multiply(1.0 / span);
	}
}
