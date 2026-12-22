package com.kinetic_ripper;

/** 밸런스 수치 모음. 숫자만 바꾸고 다시 빌드하면 된다. (20틱 = 1초) */
public final class RipperConfig {
	// ---- 콤보 ----
	public static final float COMBO_RADIUS = 4.5f;
	/** 이 거리 안의 몹은 뒤에 있어도 맞는다. */
	public static final float NEAR_RADIUS = 2.4f;
	/** 앞쪽 호의 절반 각도(도). */
	public static final float ARC_HALF_ANGLE = 100f;
	public static final float FINISHER_RADIUS = 5.2f;
	public static final float VERTICAL_REACH = 2.6f;
	public static final float[] COMBO_DAMAGE = {7f, 5f, 11f};
	public static final int[] COMBO_TICKS = {8, 8, 13};
	public static final int COMBO_RESET_TICKS = 28;
	/** 2타 뒤에 이어지는 틱 피해. */
	public static final int SHRED_HITS = 3;
	public static final int SHRED_INTERVAL = 2;
	public static final float SHRED_DAMAGE = 1.75f;
	public static final double PULL_STRENGTH = 0.32;
	public static final double FINISHER_KNOCKBACK = 1.45;

	// ---- 키네틱 보정 ----
	/** RPM 100 일 때 피해 증가 비율. */
	public static final float RPM_DAMAGE_BONUS = 0.5f;
	/** 이동 속도(블록/틱)당 추가 피해와 상한. */
	public static final float SPEED_DAMAGE = 7f;
	public static final float SPEED_DAMAGE_CAP = 10f;
	/** 걷기 속도 정도는 추가 피해로 치지 않는다. */
	public static final double SPEED_THRESHOLD = 0.23;
	public static final int[] HITSTOP_TICKS = {2, 2, 4};

	// ---- RPM / 열 ----
	public static final float RPM_MAX = 100f;
	public static final float RPM_PER_SWING = 4f;
	public static final float RPM_PER_HIT = 3f;
	public static final float RPM_PER_HIT_CAP = 14f;
	public static final float RPM_PER_LATCH = 6f;
	public static final int RPM_IDLE_TICKS = 60;
	public static final float RPM_DECAY = 1.5f;
	public static final int RPM_DECAY_INTERVAL = 4;

	// ---- 열 방출 ----
	public static final float VENT_RESET_RPM = 60f;
	public static final float VENT_RADIUS = 5f;
	public static final float VENT_DAMAGE = 4f;
	public static final double VENT_KNOCKBACK = 1.25;

	// ---- 오버드라이브 ----
	public static final float OVERDRIVE_MIN_RPM = 40f;
	public static final float OVERDRIVE_COST = 40f;
	public static final int OVERDRIVE_TICKS = 30;
	public static final int OVERDRIVE_INTERVAL = 3;
	public static final float OVERDRIVE_RADIUS = 4.5f;
	public static final float OVERDRIVE_DAMAGE = 2.5f;
	public static final int OVERDRIVE_FIRE_SECONDS = 3;

	// ---- 와이어 훅 ----
	public static final double HOOK_SPEED = 3.4;
	public static final double HOOK_RANGE = 42;
	public static final double HOOK_BREAK_RANGE = 52;
	public static final int HOOK_COOLDOWN = 4;
	public static final int HOOK_MAX_LATCH_TICKS = 60;
	public static final double PULL_SPEED_START = 0.9;
	public static final double PULL_SPEED_MAX = 2.0;
	public static final double PULL_ACCEL = 0.14;
	public static final double RELEASE_LIFT = 0.55;
	public static final double RELEASE_FORWARD = 0.35;
	public static final double RELEASE_SPEED_CAP = 2.4;

	// ---- 다이브 컷 ----
	public static final int DIVE_MAX_TICKS = 24;
	public static final float DIVE_PASS_RADIUS = 2.4f;
	public static final float DIVE_PASS_DAMAGE = 6f;
	public static final float DIVE_RADIUS = 5.5f;
	public static final float DIVE_DAMAGE = 11f;

	private RipperConfig() {
	}

	/** RPM 이 높을수록 베기 간격이 짧아진다. */
	public static int comboTicks(int combo, float rpm) {
		return Math.max(5, Math.round(COMBO_TICKS[combo] * (1f - 0.25f * rpm / RPM_MAX)));
	}
}
