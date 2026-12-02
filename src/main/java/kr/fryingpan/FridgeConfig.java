package kr.fryingpan;

/** 냉장고 숫자. 바꾸고 다시 빌드하면 밸런스가 바뀐다. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class FridgeConfig {
	// 냉기 중첩 (패시브)
	public static final int MAX_CHILL = 6;
	public static final int CHILL_TICKS = 100;            // 마지막으로 냉기를 맞고 5초가 지나면 녹는다.
	public static final double CHILL_SLOW = 0.08;         // 1중첩마다 이동·공격 속도 -8%
	public static final double CHILL_ATTACK_DELAY = 0.15; // 몹의 다음 근접 공격이 1중첩마다 15% 늦어진다.
	public static final int HIGH_CHILL = 4;               // 이만큼 쌓이면 '깊은 냉기'
	public static final float CHILL_DAMAGE = 1.0F;        // 강타·콜드 스냅: 맞기 전 1중첩마다 추가 냉기 피해
	public static final float FROZEN_DAMAGE = 4.0F;       // 결빙 또는 깊은 냉기면 더
	public static final int FREEZE_TICKS = 30;            // 최대 중첩에서 얼어붙는 시간
	public static final int FREEZE_DELAY = 2;
	public static final int FREEZE_AGAIN = 60;            // 녹은 뒤 3초 동안은 중첩만으로 다시 얼지 않는다.
	public static final int CHILL_AFTER_FREEZE = 2;

	// 좌클릭: 도어 스윙 & 냉기 강타
	public static final int INTERVAL = 16;
	public static final int HIT_DELAY = 5;
	public static final double RANGE = 3.8;
	public static final double ANGLE = 55.0;
	public static final float DAMAGE = 10.0F;
	public static final double KNOCKBACK = 0.7;
	public static final double WAVE_RANGE = 6.0;          // 문짝 너머로 퍼지는 냉기 파동
	public static final double WAVE_ANGLE = 35.0;
	public static final float WAVE_DAMAGE = 3.0F;

	// 우클릭: 냉기 브레스 & 얼음 파편
	public static final int BREATH_COOLDOWN = 80;
	public static final int BREATH_TICKS = 16;
	public static final int BREATH_PULSE = 4;             // 4틱마다 한 번, 모두 4번
	public static final double BREATH_RANGE = 8.0;
	public static final double BREATH_ANGLE = 25.0;
	public static final float BREATH_DAMAGE = 2.5F;
	public static final int BREATH_SLOW_TICKS = 40;

	// F: 콜드 스냅
	public static final int SNAP_COOLDOWN = 500;          // 25초
	public static final int SNAP_OPEN_TICK = 6;           // 문이 활짝 열리는 때
	public static final int SNAP_TICK = 10;
	public static final int SNAP_END = 34;
	public static final double SNAP_RADIUS = 7.0;
	public static final float SNAP_DAMAGE = 12.0F;
	public static final float SNAP_COLD = 8.0F;
	public static final double SNAP_KNOCKBACK = 1.1;
	public static final double SNAP_LIFT = 0.35;
	public static final int SNAP_FREEZE_DELAY = 6;        // 밀려난 뒤 착지하면 언다.
	public static final int SNAP_FREEZE = 60;
	public static final int SNAP_SLOW_TICKS = 120;
	public static final int SNAP_GUARD_TICKS = 60;        // 쓴 사람은 저항 II
	public static final int SNAP_SPIKES = 8;

	// 인챈트
	public static final int DEEP_FREEZE_TICKS = 6;        // 급속 냉동: 결빙 +0.3초
	public static final float DEEP_FREEZE_DAMAGE = 1.0F;  // 급속 냉동: 결빙 추가 피해
	public static final float CORE_DAMAGE = 0.5F;         // 냉기 코어: 냉기 피해
	public static final double DOOR_RANGE = 1.0;          // 대형 도어: 거리
	public static final int SAVER_BREATH = 8;             // 절전 모드: 브레스 재사용
	public static final int SAVER_SNAP = 30;              // 절전 모드: F 재사용

	private FridgeConfig() {
	}
}
