package kr.fryingpan;

/** 숫자를 바꾸고 다시 빌드하면 밸런스가 바뀐다. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class PanConfig {
	// 기본 공격
	public static final double ATTACK_DAMAGE = 12.0;
	public static final double ATTACK_SPEED = 1.2;
	public static final float CRIT_MULTIPLIER = 2.0F;  // 바닐라 크리티컬은 1.5배
	public static final int ENCHANTABILITY = 15;
	public static final double EXTRA_REACH = 1.0;      // 기본 3블록 → 4블록
	public static final double SPLASH_RADIUS = 1.75;   // 맞은 대상 주변도 타격
	public static final float SPLASH_DAMAGE = 7.0F;
	public static final int EXTRA_SWING_TICKS = 4;     // 휘두르는 모션 6틱 → 10틱

	// F 특수공격
	public static final int SPECIAL_COOLDOWN = 160;    // 8초
	public static final float SPECIAL_DAMAGE = 18.0F;
	public static final double SPECIAL_RADIUS = 5.0;
	public static final float SPECIAL_BURN_SECONDS = 4.0F;

	// 전용 인챈트 (레벨당 수치)
	public static final float WEIGHT_DAMAGE = 0.15F;   // 무게: 특수공격·광역 피해 +15% (평타는 weight.json)
	public static final float RIPOSTE_DAMAGE = 3.0F;   // 되받아치기: 반사 피해
	public static final double SIZZLE_RADIUS = 1.0;    // 지글지글: 특수공격 반경
	public static final float SIZZLE_BURN_SECONDS = 2.0F;

	private PanConfig() {
	}
}
