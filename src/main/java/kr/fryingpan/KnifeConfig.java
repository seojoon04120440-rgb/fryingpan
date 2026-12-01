package kr.fryingpan;

/** 원목 나이프 블록 수치 (시간은 틱, 20틱 = 1초) */
public final class KnifeConfig {
	// 칼집과 투척 연쇄
	public static final int SLOTS = 8;                    // 칼집에 꽂힌 칼
	public static final int RESTOCK_TICKS = 16;           // 0.8초에 한 자루씩 보충
	public static final int CHAIN_MAX = 8;
	public static final int CHAIN_TICKS = 80;             // 4초 동안 못 맞히면 끊긴다
	public static final float CHAIN_PIERCE = 0.25F;       // 연쇄 1당 방어구 무시 피해

	// 좌클릭: 스냅 투척 (붙어 있는 적은 블록으로 후려치기)
	public static final int THROW_INTERVAL = 10;          // 0.5초. 연쇄 2당 1틱씩 빨라진다.
	public static final float THROW_DAMAGE = 5.0F;
	public static final float THROW_PIERCE = 1.5F;
	public static final double THROW_SPEED = 2.2;         // 틱당 거리
	public static final double THROW_RANGE = 24.0;
	public static final double BASH_RANGE = 2.4;
	public static final double BASH_ANGLE = 45.0;
	public static final float BASH_DAMAGE = 5.0F;
	public static final double BASH_KNOCKBACK = 0.5;
	public static final int BASH_RESTOCK = 2;             // 후려치면 칼 2자루 보충

	// 우클릭: 부채꼴 5연발
	public static final int FAN_KNIVES = 5;
	public static final double FAN_SPREAD = 12.0;         // 칼 사이의 각도
	public static final float FAN_DAMAGE = 4.0F;
	public static final float FAN_PIERCE = 1.0F;
	public static final double FAN_SPEED = 1.8;
	public static final double FAN_RANGE = 12.0;
	public static final double FAN_KNOCKBACK = 0.35;
	public static final int FAN_PER_TARGET = 2;           // 한 적에게는 두 자루까지만
	public static final int FAN_COOLDOWN = 60;            // 3초

	public static final int STUCK_TICKS = 20;             // 벽에 꽂힌 칼이 남는 시간

	// F: 블레이드 레인
	public static final double RAIN_AIM = 24.0;
	public static final int RAIN_KNIVES = 36;
	public static final double RAIN_RADIUS = 5.0;
	public static final double RAIN_HEIGHT = 8.0;
	public static final int RAIN_DEPLOY = 12;             // 칼이 펼쳐지는 시간
	public static final int RAIN_START = 16;              // 첫 칼이 떨어지기 시작
	public static final double RAIN_FALL = 1.6;
	public static final int RAIN_FIRST_HIT = 22;
	public static final int RAIN_HIT_INTERVAL = 5;
	public static final int RAIN_HITS = 8;
	public static final float RAIN_PIERCE = 2.5F;         // 타당 방어구 무시 피해
	public static final int RAIN_STUN = 10;
	public static final int RAIN_SLOW = 40;
	public static final int RAIN_COOLDOWN = 480;          // 24초

	// 인챈트 (레벨당)
	public static final float HONED_PIERCE = 0.5F;        // 숫돌질
	public static final int EXTRA_SLOTS = 2;              // 넓은 칼집
	public static final int SWIFT_RESTOCK = 2;            // 빠른 보충: 보충 간격
	public static final int SWIFT_FAN = 5;                // 빠른 보충: 산탄 재사용
	public static final float STORM_PIERCE = 0.25F;       // 칼날 폭풍: F 타당
	public static final int STORM_COOLDOWN = 20;

	private KnifeConfig() {
	}
}
