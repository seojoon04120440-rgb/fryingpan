package com.forearm_saw_gauntlet;

/** 밸런스 수치 모음. 숫자만 바꾸고 다시 빌드하면 된다. (20틱 = 1초) */
public final class GauntletConfig {
	// ---- 전개 ----
	/** 전개 유지 시간. 때리면 조금씩 늘어난다. */
	public static final int HOLD_TICKS = 160;
	public static final int HOLD_PER_HIT = 6;
	/** 수납 뒤 다시 펼 수 있을 때까지. */
	public static final int COOLDOWN_TICKS = 80;

	// ---- 돌진 ----
	/** 전개 중에 다시 돌진할 수 있을 때까지. */
	public static final int DASH_COOLDOWN_TICKS = 80;
	public static final int DASH_TICKS = 7;
	public static final double DASH_SPEED = 1.25;
	public static final double DASH_REACH = 1.5;
	public static final float DASH_DAMAGE = 9f;
	public static final int DASH_HITSTOP = 5;

	// ---- 연속 베기 ----
	/** 다음 베기까지의 간격. */
	public static final int SWING_INTERVAL = 9;
	/** 날이 지나가는 틱. 이 동안 각도를 나눠 판정한다. */
	public static final int SWING_FROM = 3, SWING_TO = 7;
	public static final float SWING_START_ANGLE = -95f, SWING_END_ANGLE = 115f;
	/** 한 틱에 날이 덮는 폭(도). 이웃한 틱끼리 겹쳐서 정면의 적은 두 번 갈린다. */
	public static final float SWING_WIDTH = 46f;
	public static final double SWING_REACH = 4.2;
	public static final float SWING_DAMAGE = 6f;
	public static final float SWING_SECOND_DAMAGE = 3f;
	public static final int SWING_HITSTOP = 2;

	// ---- 과부하 피니시 ----
	/** 두 팔을 모았다가 터지는 틱, 끝나고 접히는 틱. */
	public static final int OVERLOAD_BLAST_TICK = 9, OVERLOAD_END_TICK = 15;
	public static final double OVERLOAD_RADIUS = 5.5;
	public static final float OVERLOAD_DAMAGE = 16f;
	public static final double OVERLOAD_KNOCKBACK = 1.5;
	public static final int OVERLOAD_HITSTOP = 6;

	/** HUD 가 거리를 보여 주는 최대 사거리. 돌진이 닿을 만한 거리다. */
	public static final double TARGET_RANGE = 12;

	private GauntletConfig() {
	}
}
