package kr.fryingpan;

/** 업소용 중화 화구 캐논 수치 (시간은 틱, 20틱 = 1초) */
public final class WokConfig {
	// 좌클릭: 화구 헤드 후려치기
	public static final int SMASH_INTERVAL = 14;          // 0.7초
	public static final int SMASH_DELAY = 4;              // 휘두른 뒤 닿는 순간
	public static final double SMASH_RANGE = 4.2;
	public static final double SMASH_ANGLE = 55.0;
	public static final float SMASH_DAMAGE = 9.0F;
	public static final float SMASH_FLAME = 3.0F;         // 짧은 화염 폭발
	public static final float SMASH_MARK_BONUS = 1.5F;    // 과열 표식 1당 더 터지는 화염 피해
	public static final double SMASH_KNOCKBACK = 0.8;
	public static final int SMASH_BURN_SECONDS = 3;

	// 우클릭 꾹: 업소용 화염 방사
	public static final int IGNITE_TICKS = 4;             // 점화
	public static final double SPRAY_RANGE = 9.0;
	public static final double SPRAY_WIDTH = 0.6;         // 불기둥 반지름 (노즐 앞)
	public static final double SPRAY_SPREAD = 0.12;       // 1블록 멀어질 때마다 늘어나는 반지름
	public static final int SPRAY_INTERVAL = 5;           // 0.25초
	public static final float SPRAY_DAMAGE = 2.0F;
	public static final int SPRAY_BURN_SECONDS = 3;

	// 패시브: 과열 표식
	public static final int MAX_MARKS = 5;
	public static final int MARK_TICKS = 120;             // 6초
	public static final int MARK_BURN_INTERVAL = 20;
	public static final float MARK_BURN_DAMAGE = 0.4F;    // 표식 1당 1초마다
	public static final double ARMOR_PER_MARK = 0.08;     // 방어력 -8%
	public static final float BURST_DAMAGE = 8.0F;
	public static final float BURST_SPLASH = 5.0F;
	public static final double BURST_RADIUS = 3.0;
	public static final double BURST_KNOCKBACK = 0.9;
	public static final int BURST_STUN = 8;
	public static final int BURST_LOCK = 40;              // 터진 뒤 2초는 표식이 안 쌓인다

	// F: 화염 용오름
	public static final double STORM_DISTANCE = 7.0;
	public static final double STORM_RADIUS = 4.5;
	public static final double STORM_HEIGHT = 6.0;
	public static final double STORM_LIFT = 2.6;          // 이 높이까지 띄운다
	public static final int STORM_TICKS = 70;             // 3.5초
	public static final int STORM_INTERVAL = 5;
	public static final float STORM_DAMAGE = 2.0F;
	public static final int STORM_MARK_INTERVAL = 20;
	public static final double BLAST_RADIUS = 5.5;
	public static final float BLAST_DAMAGE = 10.0F;
	public static final double BLAST_KNOCKBACK = 1.5;
	public static final int BLAST_MARKS = 2;
	public static final int STORM_COOLDOWN = 500;         // 25초

	// 인챈트 (레벨당)
	public static final float WOK_HEI_SPRAY = 0.4F;       // 불맛: 방사 타당
	public static final float WOK_HEI_SMASH = 1.0F;       // 불맛: 후려치기 화염
	public static final double BLUE_FLAME_RANGE = 1.0;    // 푸른 불꽃: 방사 거리
	public static final int BLUE_FLAME_TICKS = 20;        // 푸른 불꽃: 표식 지속
	public static final int VALVE_INTERVAL = 1;           // 고압 밸브: 좌클릭 간격
	public static final int VALVE_COOLDOWN = 30;          // 고압 밸브: F 재사용
	public static final float MASTER_TICK = 0.25F;        // 용오름 달인: F 타당
	public static final float MASTER_BLAST = 2.0F;        // 용오름 달인: 마지막 폭발

	private WokConfig() {
	}
}
