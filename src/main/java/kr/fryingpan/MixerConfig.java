package kr.fryingpan;

/** 전기 핸드믹서 밸런스. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class MixerConfig {
	// 좌클릭: 초고속 연타 (누르고 있으면 약 0.15초마다)
	public static final double ATTACK_DAMAGE = 2.0;
	public static final double ATTACK_SPEED = 7.0;
	public static final int SPIN_LINGER = 8;           // 때린 뒤 거품기가 도는 시간

	// 우클릭 꾹: 흡입 소용돌이
	public static final double VORTEX_RANGE = 7.0;
	public static final double VORTEX_ANGLE = 35.0;    // 원뿔의 절반 각도(도)
	public static final double VORTEX_PULL = 0.5;      // 끌려오는 속도(블록/틱)
	public static final double VORTEX_HOLD = 1.8;      // 이 거리 앞으로 모인다
	public static final float VORTEX_DAMAGE = 1.0F;
	public static final int VORTEX_INTERVAL = 4;       // 0.2초마다 피해
	public static final int VORTEX_MAX_TICKS = 60;     // 최대 3초
	public static final int VORTEX_MIN_COOLDOWN = 20;
	public static final int VORTEX_COOLDOWN_RATE = 2;  // 쓴 시간의 2배만큼 쿨타임

	// F: 터보 과부하
	public static final int TURBO_TICKS = 100;         // 5초
	public static final double TURBO_ATTACK_SPEED = 6.0; // 공격속도 추가
	public static final float SHOCK_DAMAGE = 1.0F;     // 방어구를 무시하는 감전 피해
	public static final int SHOCK_STUN_TICKS = 10;
	public static final int OVERHEAT_TICKS = 60;       // 과열 3초
	public static final int TURBO_COOLDOWN = 400;      // 발동부터 20초

	// 전용 인챈트 (레벨당 수치). 날 연마의 +0.4 는 beater_edge.json 에 있다.
	public static final double SUCTION_RANGE = 1.5;    // 강력 흡입
	public static final double SUCTION_PULL = 0.1;
	public static final float VOLTAGE_DAMAGE = 0.4F;   // 고전압
	public static final int COOLING_OVERHEAT = 15;     // 냉각 팬
	public static final int COOLING_COOLDOWN = 40;

	private MixerConfig() {
	}
}
