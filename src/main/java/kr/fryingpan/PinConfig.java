package kr.fryingpan;

/** 밀대 밸런스. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class PinConfig {
	// 좌클릭: 굴리기 (광역이라 데미지가 낮다)
	public static final float ROLL_DAMAGE = 5.0F;
	public static final int ROLL_COOLDOWN = 24;        // 1.2초
	public static final int ROLL_TICKS = 16;
	public static final double ROLL_SPEED = 0.65;      // 틱당 블록 → 약 10블록 전진
	public static final double ROLL_HALF_WIDTH = 2.4;  // 폭 약 4.8블록

	public static final double ROLL_KNOCKBACK = 1.1;   // 바닐라 기본 넉백은 0.4

	// 전용 인챈트 (레벨당 수치)
	public static final float GIANT_SCALE = 0.25F;     // 거대화: 길이·폭 +25%
	public static final double GIANT_PRESS_RADIUS = 0.6;
	public static final int LONG_ROLL_TICKS = 5;       // 멀리 굴리기: 약 +3블록
	public static final int STICKY_SLOW_TICKS = 60;    // 끈적 반죽: 둔화 시간

	// 우클릭: 빙글빙글 휘두르기
	public static final float SPIN_DAMAGE = 8.0F;
	public static final int SPIN_COOLDOWN = 80;        // 4초
	public static final int SPIN_TICKS = 8;            // 한 바퀴 도는 시간
	public static final double SPIN_RADIUS = 3.8;
	public static final double SPIN_KNOCKBACK = 1.4;

	// F: 납작 프레스
	public static final int PRESS_COOLDOWN = 200;      // 10초
	public static final float PRESS_DAMAGE = 16.0F;
	public static final double PRESS_RADIUS = 4.0;
	public static final double PRESS_RANGE = 16.0;     // 조준 가능 거리
	public static final int PRESS_SLOW_TICKS = 80;     // 4초

	private PinConfig() {
	}
}
