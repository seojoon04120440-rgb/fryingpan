package kr.fryingpan;

/** 피자 커터 톱날창 수치 (시간은 틱, 20틱 = 1초) */
public final class PizzaConfig {
	// 회전 토크
	public static final int TORQUE_MAX = 10;
	public static final float TORQUE_PIERCE = 0.25F;     // 토크 1당 방어구 무시 절단 피해
	public static final double KNOCKBACK = 0.3;
	public static final double TORQUE_KNOCKBACK = 0.05;  // 토크 1당 밀치기
	public static final int BLEED_TORQUE = 5;            // 이 토크부터 출혈과 경직
	public static final int TURBO_TORQUE = 6;            // 이 토크부터 날이 풀가속 모양
	public static final int STAGGER = 6;                 // 0.3초 경직
	public static final double WALK_STEP = 5.0;          // 이만큼 걸으면 토크 +1
	public static final int DECAY_AFTER = 100;           // 5초 동안 안 쌓이면
	public static final int DECAY_INTERVAL = 20;         // 1초에 1씩 식는다

	// 좌클릭: 찌르기와 긁어베기
	public static final float SLASH_DAMAGE = 6.0F;
	public static final int SLASH_INTERVAL = 11;         // 0.55초
	public static final int SLASH_HIT_DELAY = 3;
	public static final double THRUST_RANGE = 4.6;
	public static final double THRUST_ANGLE = 28.0;      // 정면에서 좌우로
	public static final double SLASH_RANGE = 4.0;
	public static final double SLASH_ANGLE = 62.0;
	public static final int HIT_GAIN = 2;                // 베어 맞히면 토크 +2
	public static final int SPEND = 1;                   // 토크 1을 써서
	public static final float SPEND_PIERCE = 1.5F;       // 추가 절단 피해와 출혈

	// 우클릭: 휠 돌진
	public static final int DASH_TICKS = 9;
	public static final double DASH_SPEED = 0.9;         // 틱당 거리 (모두 8블록 안팎)
	public static final double DASH_WIDTH = 1.2;
	public static final double DASH_AHEAD = 1.8;
	public static final float DASH_DAMAGE = 6.0F;
	public static final double DASH_KNOCKBACK = 0.4;     // 기본 밀치기에 더한다
	public static final int DASH_COOLDOWN = 120;         // 6초
	public static final int DASH_SPEED_EFFECT = 40;      // 돌진 뒤 신속 II 2초

	// F: 부메랑 메가 커터
	public static final int THROW_DELAY = 6;
	public static final double FINALE_RANGE = 14.0;
	public static final int OUT_TICKS = 14;
	public static final int BACK_TICKS = 16;
	public static final double OUT_CURVE = 0.6;          // 나갈 때는 살짝 오른쪽
	public static final double BACK_CURVE = 2.4;         // 돌아올 때는 왼쪽으로 크게 휜다
	public static final double BLADE_RADIUS = 1.7;
	public static final float BLADE_SIZE = 2.4F;
	public static final float FINALE_DAMAGE = 7.0F;      // 나갈 때와 올 때 각각
	public static final float FINALE_PIERCE = 2.5F;
	public static final int FINALE_BLEED = 2;
	public static final int FINALE_STUN = 12;
	public static final int RETURN_TORQUE = 6;
	public static final int FINALE_COOLDOWN = 440;       // 22초

	// 인챈트 (레벨당)
	public static final float SHARP_PIERCE = 0.5F;       // 날카로운 톱니
	public static final int HIGH_TORQUE = 2;             // 고토크 모터: 최대 토크
	public static final double LONG_REACH = 0.4;         // 긴 샤프트: 참격 거리
	public static final int LONG_DASH_COOLDOWN = 10;     // 긴 샤프트: 돌진 재사용
	public static final float MEGA_DAMAGE = 1.0F;        // 메가 커터: F 한 번당 절단 피해
	public static final int MEGA_COOLDOWN = 20;

	private PizzaConfig() {
	}
}
