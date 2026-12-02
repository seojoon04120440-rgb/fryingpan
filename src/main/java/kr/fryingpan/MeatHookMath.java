package kr.fryingpan;

import net.minecraft.util.math.Vec3d;

/** 와이어를 타고 날아갈 때의 속도 (움직임은 쏜 사람의 클라이언트가 이 계산으로 만든다) */
public final class MeatHookMath {
	private MeatHookMath() {
	}

	/** from(몸 가운데)에서 anchor 로 당겨지는 이번 틱의 속도 */
	public static Vec3d reel(Vec3d from, Vec3d anchor, int age, boolean onGround, boolean blocked) {
		Vec3d to = anchor.subtract(from);
		double distance = to.length();
		if (distance < 0.01) {
			return Vec3d.ZERO;
		}
		double speed = Math.min(distance, Math.min(MeatHookConfig.REEL_SPEED, 0.6 + age * 0.3));
		Vec3d velocity = to.multiply(speed / distance);
		if (onGround && age < 3) {
			velocity = velocity.add(0.0, 0.3, 0.0); // 바닥에 끌리지 않게 살짝 뜬다.
		}
		if (blocked && to.y > -1.0) {
			velocity = new Vec3d(velocity.x, Math.max(velocity.y, 0.5), velocity.z); // 벽에 걸리면 타고 오른다.
		}
		return velocity;
	}
}
