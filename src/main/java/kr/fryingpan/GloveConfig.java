package kr.fryingpan;

/** 고무장갑 밸런스. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class GloveConfig {
	// 좌클릭: 3단 콤보 (오른손 잽 → 왼손 스트레이트 → 오른손 훅)
	public static final double ATTACK_DAMAGE = 5.0;
	public static final double ATTACK_SPEED = 4.0;       // 검 1.6 의 2.5배
	public static final float CHARGED = 0.8F;            // 공격 게이지가 이만큼 차야 콤보로 인정
	public static final int COMBO_WINDOW = 30;           // 다음 타격까지 허용 시간
	public static final float COMBO_TRUE_DAMAGE = 7.0F;  // 3타: 방어구 무시 추가 피해
	public static final float COMBO_AREA_DAMAGE = 6.0F;  // 3타: 주변 충격 피해
	public static final double COMBO_RANGE = 2.5;
	public static final double COMBO_ANGLE = 70.0;       // 부채꼴의 절반 각도(도)
	public static final double COMBO_KNOCKBACK = 1.3;

	// 패시브: 위빙 회피와 절연
	public static final float DODGE_CHANCE = 0.25F;
	public static final float GUARD_DODGE_CHANCE = 0.45F;
	public static final int DODGE_GRACE = 10;            // 피한 직후 같은 상대의 연속 타격도 피함
	public static final double WEAVE_SPEED = 0.45;
	public static final float ELEMENT_TAKEN = 0.2F;      // 불·전기 피해 80% 감소
	public static final float GUARD_TAKEN = 0.4F;        // 가드 중 적의 피해 60% 감소

	// 우클릭 가드: 투사체 포획과 반사
	public static final int CATCH_MAX = 4;
	public static final double THROW_SPEED = 2.0;        // 잡을 때 속도의 2배
	public static final float THROW_DAMAGE = 1.5F;       // 원래 피해의 1.5배

	// F: 고무 난타 러시
	public static final int RUSH_TICKS = 50;             // 2.5초
	public static final int RUSH_HITS = 18;
	public static final double RUSH_INTERVAL = 2.4;      // 0.12초
	public static final int RUSH_WINDUP = 3;
	public static final double RUSH_RANGE = 3.5;
	public static final double RUSH_ANGLE = 55.0;
	public static final float RUSH_HIT_DAMAGE = 1.75F;
	public static final float RUSH_ENCHANT_SHARE = 0.25F; // 날카로움 같은 추가 피해는 연타마다 1/4만
	public static final float FINISH_DAMAGE = 16.0F;     // 방어구 무시
	public static final double FINISH_KNOCKBACK = 2.6;
	public static final int RUSH_COOLDOWN = 400;         // 발동부터 20초

	// 전용 인챈트 (레벨당 수치)
	public static final float BURST_COMBO_DAMAGE = 2.0F; // 콤보 폭발
	public static final float BURST_FINISH_DAMAGE = 3.0F;
	public static final float WEAVING_CHANCE = 0.05F;    // 위빙 달인
	public static final float RETURN_DAMAGE = 0.25F;     // 되돌려주기: 반사 피해 +25%
	public static final int RETURN_CAPACITY = 2;
	public static final int RUSH_MASTER_TICKS = 60;      // 러시 달인: 재사용 -3초

	public static final double SHOCKWAVE_RANGE = 0.75;   // 충격파 장갑
	public static final float SHOCKWAVE_DAMAGE = 2.0F;
	public static final float TASTY_HEAL = 1.0F;         // 찰진 손맛

	private GloveConfig() {
	}
}
