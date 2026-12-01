package kr.fryingpan;

/** 무쇠 웍 수치 (시간은 틱, 20틱 = 1초) */
public final class IronWokConfig {
	// 패시브: 축열
	public static final int MAX_HEAT = 10;
	public static final int HOT = 5;                     // 이 단계부터 화상 + 방어력 약화
	public static final int COOL_DELAY = 160;            // 8초 동안 안 쌓이면 식기 시작
	public static final int COOL_INTERVAL = 30;          // 1.5초에 1씩
	public static final int HURT_GAP = 10;               // 맞아서 쌓이는 간격
	public static final int SEAR_BURN_SECONDS = 4;
	public static final int SEAR_TICKS = 100;            // 방어력 약화 5초
	public static final double SEAR_ARMOR = 0.3;         // -30%

	// 좌클릭: 퍼 올리기 강타
	public static final int INTERVAL = 12;               // 0.6초
	public static final int HIT_DELAY = 4;
	public static final double RANGE = 3.8;
	public static final double ANGLE = 60.0;
	public static final float DAMAGE = 9.0F;
	public static final float HEAT_DAMAGE = 0.4F;        // 1단당 타격
	public static final float HEAT_FLAME = 0.5F;         // 1단당 추가 화염
	public static final float HEAT_SPLASH = 0.3F;        // 1단당 주변 불꽃
	public static final double SPLASH_RADIUS = 2.5;
	public static final double KNOCKBACK = 0.5;
	public static final double LIFT = 0.42;

	// 우클릭: 튕겨내기
	public static final int PARRY_TICKS = 10;            // 0.5초
	public static final int PUSH_DELAY = 2;
	public static final double PUSH_RANGE = 3.6;
	public static final double PUSH_ANGLE = 70.0;
	public static final float PUSH_DAMAGE = 4.0F;
	public static final double PUSH_KNOCKBACK = 1.5;
	public static final int PARRY_COOLDOWN = 60;         // 3초
	public static final int PARRY_HEAT = 2;
	public static final int PARRY_BUFF = 40;             // 저항 I + 신속 I 2초
	public static final double DEFLECT_REACH = 2.0;
	public static final double DEFLECT_SPEED = 1.0;

	// F: 화염 볶음 폭발
	public static final int BLAST_TICK = 14;
	public static final int BLAST_END = 22;
	public static final double BLAST_AHEAD = 1.5;        // 폭발 중심은 앞쪽
	public static final double BLAST_RADIUS = 4.5;
	public static final double HEAT_RADIUS = 0.25;       // 1단당 (10단이면 7블록)
	public static final float BLAST_DAMAGE = 10.0F;      // 타격
	public static final float BLAST_HEAT_DAMAGE = 0.8F;
	public static final float BLAST_FLAME = 6.0F;        // 화염
	public static final float BLAST_HEAT_FLAME = 0.6F;
	public static final int BLAST_BURN_SECONDS = 6;
	public static final double BLAST_KNOCKBACK = 1.3;
	public static final double BLAST_LIFT = 0.45;
	public static final int BLAST_COOLDOWN = 400;        // 20초

	// 인챈트 (레벨당)
	public static final float SEASONED_DAMAGE = 1.0F;    // 길들인 무쇠
	public static final int RETENTION_HEAT = 2;          // 축열 무쇠
	public static final int RETENTION_TICKS = 60;
	public static final int REBOUND_COOLDOWN = 6;        // 철벽 튕기기
	public static final float REBOUND_DAMAGE = 1.5F;
	public static final float FEAST_DAMAGE = 2.0F;       // 불꽃 한 상
	public static final int FEAST_COOLDOWN = 20;

	private IronWokConfig() {
	}
}
