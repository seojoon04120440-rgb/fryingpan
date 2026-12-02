package kr.fryingpan;

/** 피자 커터 휠 수치 (시간은 틱, 20틱 = 1초) */
public final class WheelConfig {
	// 패시브: 휠 가속
	public static final int MAX_STACKS = 6;
	public static final int STACK_TICKS = 60;            // 3초 안에 다시 못 맞히면 식는다
	public static final float STACK_PIERCE = 0.35F;      // 1중첩당 방어구 무시 절단 피해
	public static final int HOT_STACKS = 3;              // 이 중첩부터 출혈 2, 경직이 길어진다

	// 좌클릭: 퀵 휠 슬래시
	public static final int INTERVAL = 9;                // 0.45초
	public static final int STACKS_PER_STEP = 2;         // 2중첩마다 간격 -1틱 (6중첩 0.3초)
	public static final int HIT_DELAY = 2;
	public static final double RANGE = 3.2;
	public static final double ANGLE = 55.0;
	public static final float DAMAGE = 5.0F;
	public static final double KNOCKBACK = 0.15;         // 짧은 사거리라 거의 밀지 않는다
	public static final int STAGGER = 4;                 // 0.2초
	public static final int HOT_STAGGER = 6;
	public static final int STAGGER_EVERY = 30;          // 같은 적은 1.5초에 한 번만 경직

	// 우클릭: 휠 대시 컷
	public static final int DASH_TICKS = 5;
	public static final double DASH_SPEED = 0.75;        // 틱당 거리 (모두 3.5블록 안팎)
	public static final double DASH_WIDTH = 1.1;
	public static final double DASH_AHEAD = 1.2;
	public static final float DASH_DAMAGE = 6.0F;
	public static final int DASH_COOLDOWN = 50;          // 2.5초
	public static final int DASH_SPEED_EFFECT = 30;      // 베고 나면 신속 I 1.5초

	// F: 초고속 휠 셰레더
	public static final int SHRED_TICKS = 30;
	public static final int SHRED_INTERVAL = 3;          // 10타
	public static final double SHRED_AROUND = 3.0;       // 몸 둘레
	public static final double SHRED_FRONT = 4.5;        // 정면 부채꼴
	public static final double SHRED_ANGLE = 60.0;
	public static final float SHRED_DAMAGE = 1.6F;       // 방어구 무시
	public static final float SHRED_STACK = 0.1F;        // 1중첩당
	public static final int SHRED_STUN = 5;
	public static final int FINISH_TICK = 34;
	public static final double FINISH_RANGE = 4.8;
	public static final float FINISH_DAMAGE = 10.0F;
	public static final double FINISH_KNOCKBACK = 1.4;
	public static final int FINISH_BLEED = 3;
	public static final int SHRED_COOLDOWN = 360;        // 18초

	// 인챈트 (레벨당)
	public static final float HONE_PIERCE = 0.5F;        // 휠 연마: 가속 중 절단 피해
	public static final int BEARING_TICKS = 20;          // 고속 베어링: 가속 유지
	public static final int BEARING_STACKS = 1;          // 고속 베어링: 최대 중첩
	public static final float STEP_DAMAGE = 1.0F;        // 퀵 스텝: 대시 피해
	public static final int STEP_COOLDOWN = 6;           // 퀵 스텝: 대시 재사용
	public static final float SHRED_ENCHANT = 0.2F;      // 슈레더 장인: F 타당
	public static final int SHRED_ENCHANT_COOLDOWN = 20;

	private WheelConfig() {
	}
}
