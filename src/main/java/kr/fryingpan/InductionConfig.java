package kr.fryingpan;

/** 1구 인덕션 밸런스. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class InductionConfig {
	// 좌클릭: 자기장 배쉬
	public static final double ATTACK_DAMAGE = 9.0;
	public static final double ATTACK_SPEED = 1.6;
	public static final float BASH_SHOCK = 2.0F;         // 방어구 무시
	public static final float BASH_SHOCK_PER_LEVEL = 0.5F;
	public static final int BASH_STUN_TICKS = 6;

	// 패시브: 화력 출력 1~9단
	public static final int MAX_POWER = 9;
	public static final int POWER_TICKS = 120;           // 6초 동안 싸우지 않으면 초기화
	public static final float BURST_DAMAGE = 6.0F;       // 9단 타격의 자기장 폭발
	public static final double BURST_RADIUS = 3.0;

	// 우클릭: 국소 EMP 펄스
	public static final double PULSE_RANGE = 5.0;
	public static final double PULSE_RANGE_PER_LEVEL = 0.2;
	public static final double PULSE_ANGLE = 35.0;       // 원뿔 70도의 절반
	public static final float PULSE_DAMAGE = 6.0F;
	public static final float PULSE_DAMAGE_PER_LEVEL = 0.7F;
	public static final int PULSE_PARALYZE = 30;         // 1.5초
	public static final int PULSE_COOLDOWN = 60;

	// F: 광역 EMP 오버드라이브
	public static final int ULT_WINDUP = 10;
	public static final double ULT_RADIUS = 8.5;
	public static final float ULT_DAMAGE = 18.0F;
	public static final float ULT_DAMAGE_PER_LEVEL = 1.0F;
	public static final int ULT_STUN = 60;               // 3초
	public static final int ULT_COOLDOWN = 500;          // 25초

	// 전용 인챈트 (레벨당 수치)
	public static final float OVERCLOCK_DAMAGE = 1.0F;   // 고출력
	public static final double COIL_RANGE = 0.6;         // 광역 코일
	public static final int RESIDUAL_TICKS = 40;         // 잔류 자기장
	public static final int CHARGE_PULSE = 10;           // 급속 충전
	public static final int CHARGE_ULT = 50;

	private InductionConfig() {
	}
}
