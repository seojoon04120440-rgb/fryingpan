package kr.fryingpan;

/** 중식도 밸런스. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class CleaverConfig {
	// 좌클릭: 3단 난도질 (사선 내려베기 → 역사선 올려베기 → 수직 내려찍기)
	public static final double ATTACK_DAMAGE = 10.0;
	public static final double ATTACK_SPEED = 1.8;
	public static final float CHARGED = 0.8F;            // 공격 게이지가 이만큼 차야 콤보로 인정
	public static final int COMBO_WINDOW = 40;
	public static final float CHOP_MULTIPLIER = 1.6F;    // 3타 치명 배율
	public static final double CHOP_RANGE = 5.0;         // 전방 직선 범위
	public static final double CHOP_HALF_WIDTH = 1.2;
	public static final int GUARD_BREAK_TICKS = 100;     // 방패를 다시 못 드는 시간

	// 패시브: 출혈과 손질 완료
	public static final int BLEED_MAX = 5;
	public static final int BLEED_TICKS = 80;            // 4초
	public static final int BLEED_INTERVAL = 10;         // 0.5초
	public static final float BLEED_DAMAGE = 0.4F;       // 중첩 하나당, 방어구 무시
	public static final float BURST_DAMAGE = 10.0F;      // 손질 완료 추가 고정 피해
	public static final float BURST_HEAL = 3.0F;

	// 우클릭: 발도 일섬
	public static final int CHARGE_TICKS = 12;           // 0.6초
	public static final double DASH_RANGE = 7.0;
	public static final float DASH_DAMAGE = 16.0F;
	public static final int DASH_BLEED = 3;
	public static final int DASH_INVULNERABLE = 12;
	public static final int DASH_COOLDOWN = 120;

	// F: 주방장의 만칼 난무
	public static final int STORM_BLADES = 16;
	public static final int STORM_HOVER = 8;             // 0.4초 회전
	public static final int STORM_FLIGHT = 4;
	public static final int STORM_HITS = 4;
	public static final float STORM_HIT_DAMAGE = 4.0F;
	public static final double STORM_RADIUS = 3.5;
	public static final double STORM_AIM = 20.0;
	public static final int STORM_DROP_START = 19;
	public static final int STORM_IMPACT = 27;
	public static final int STORM_END = 38;
	public static final float STORM_FINAL_DAMAGE = 18.0F;
	public static final double STORM_FINAL_RADIUS = 4.5;
	public static final int STORM_COOLDOWN = 400;        // 20초

	// 전용 인챈트 (레벨당 수치)
	public static final float DEEP_CUT_DAMAGE = 0.15F;   // 깊은 칼집
	public static final float BUTCHER_BURST = 3.0F;      // 발골 장인
	public static final float BUTCHER_HEAL = 0.5F;
	public static final float QUICK_DRAW_DAMAGE = 3.0F;  // 쾌속 발도
	public static final int QUICK_DRAW_TICKS = 20;
	public static final float THOUSAND_DAMAGE = 0.10F;   // 천 자루 칼
	public static final int THOUSAND_TICKS = 40;

	private CleaverConfig() {
	}
}
