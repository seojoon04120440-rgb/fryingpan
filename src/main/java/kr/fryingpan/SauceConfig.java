package kr.fryingpan;

/** 케첩 & 머스타드 수치. 시간 단위는 틱(20틱 = 1초) */
public final class SauceConfig {
	// 좌클릭: 케첩 저격
	public static final int KETCHUP_INTERVAL = 14;
	public static final float KETCHUP_DAMAGE = 11.0F;
	public static final double KETCHUP_SPEED = 3.0;
	public static final double KETCHUP_RANGE = 40.0;
	public static final double KETCHUP_KNOCKBACK = 0.5;
	// 우클릭: 머스타드 연사
	public static final int MUSTARD_INTERVAL = 3;
	public static final float MUSTARD_DAMAGE = 2.0F;
	public static final double MUSTARD_SPEED = 2.4;
	public static final double MUSTARD_RANGE = 28.0;
	public static final double MUSTARD_SPREAD = 1.5;
	// 표식과 스위트 머스타드 폭발
	public static final int MARK_TICKS = 100;
	public static final float BURST_DAMAGE = 6.0F;
	public static final double BURST_RADIUS = 2.5;
	public static final int BURST_SLOW_TICKS = 40;
	public static final int BURST_GAP = 12;
	// F: 소스 대홍수
	public static final int FLOOD_TICKS = 50;
	public static final float FLOOD_DAMAGE = 3.0F;
	public static final double FLOOD_SPREAD = 30.0;
	public static final int FLOOD_COOLDOWN = 400;
	public static final double PUDDLE_RADIUS = 6.0;
	public static final int PUDDLE_DELAY = 8;
	public static final int PUDDLE_TICKS = 100;
	public static final float PUDDLE_DAMAGE = 4.0F;
	// 인챈트 (레벨당)
	public static final float THICK_KETCHUP = 2.0F;
	public static final float THICK_MUSTARD = 0.5F;
	public static final float SWEET_DAMAGE = 2.0F;
	public static final double SWEET_RADIUS = 0.5;
	public static final int STICKY_TICKS = 20;
	public static final int SQUEEZE_INTERVAL = 2;
	public static final int SQUEEZE_COOLDOWN = 50;

	private SauceConfig() {
	}
}
