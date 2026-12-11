package kr.gravityvector.power;

/** 수치 모음 (과열·오작동 페널티 없음, 짧은 재사용 대기만). */
public final class GvBalance {
	// ---- 중력 전환 ----
	/** 바라보는 면을 찾는 거리. */
	public static final double GRAVITY_AIM_RANGE = 20.0;
	public static final int GRAVITY_COOLDOWN = 8;

	// ---- 벡터 반사 ----
	/** 발동 후 반사가 유지되는 틱. */
	public static final int REFLECT_WINDOW = 12;
	/** 발동 직후 이 틱 안에 잡으면 "정타". */
	public static final int REFLECT_PERFECT = 4;
	public static final double REFLECT_RANGE = 5.5;
	public static final double REFLECT_MOB_RANGE = 4.5;
	public static final double REFLECT_SPEED_MUL = 1.4;
	public static final double REFLECT_PERFECT_SPEED_MUL = 2.2;
	public static final double REFLECT_DAMAGE_MUL = 1.25;
	public static final double REFLECT_PERFECT_DAMAGE_MUL = 2.0;
	public static final double REFLECT_MAX_SPEED = 4.5;
	public static final double MOB_PUSH = 1.1;
	public static final double MOB_PERFECT_PUSH = 1.7;
	public static final int REFLECT_COOLDOWN = 24;

	// ---- 중력 특이점 ----
	public static final double SINGULARITY_AIM_RANGE = 24.0;
	/** 완충까지 틱 (3초). */
	public static final int SINGULARITY_FULL_CHARGE = 60;
	/** 최대 유지 (6초) 후 자동 방출. */
	public static final int SINGULARITY_MAX_HOLD = 120;
	public static final double SINGULARITY_MIN_RADIUS = 5.0;
	public static final double SINGULARITY_MAX_RADIUS = 10.0;
	public static final float BURST_MIN_DAMAGE = 3.0f;
	public static final float BURST_MAX_DAMAGE = 14.0f;
	public static final int SINGULARITY_COOLDOWN = 40;

	private GvBalance() {
	}

	public static double singularityRadius(float charge) {
		return SINGULARITY_MIN_RADIUS + (SINGULARITY_MAX_RADIUS - SINGULARITY_MIN_RADIUS) * charge;
	}
}
