package kr.fryingpan;

/** 밀대 밸런스. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class PinConfig {
	// 좌클릭: 굴리기 (광역이라 데미지가 낮다)
	public static final float ROLL_DAMAGE = 5.0F;
	public static final int ROLL_COOLDOWN = 24;        // 1.2초
	public static final int ROLL_TICKS = 14;
	public static final double ROLL_SPEED = 0.6;       // 틱당 블록 → 약 8블록 전진
	public static final double ROLL_HALF_WIDTH = 2.4;  // 폭 약 4.8블록

	// F: 납작 프레스
	public static final int PRESS_COOLDOWN = 200;      // 10초
	public static final float PRESS_DAMAGE = 16.0F;
	public static final double PRESS_RADIUS = 4.0;
	public static final double PRESS_RANGE = 16.0;     // 조준 가능 거리
	public static final int PRESS_SLOW_TICKS = 80;     // 4초

	private PinConfig() {
	}
}
