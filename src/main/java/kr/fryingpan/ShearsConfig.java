package kr.fryingpan;

/** 주방 가위 밸런스. 20틱 = 1초, 체력 2 = 하트 1칸. */
public final class ShearsConfig {
	// 좌클릭: 교차 2연속 가위질. 한 번에 (방어구에 깎이는 피해 + 방어구를 무시하는 절단 피해)
	public static final float SNIP_DAMAGE = 4.5F;
	public static final float SNIP_PIERCE = 2.0F;
	public static final int SNIP_INTERVAL = 11;
	public static final int SECOND_DELAY = 4;
	public static final double SNIP_RANGE = 4.0;
	public static final double SNIP_ANGLE = 55.0;        // 정면에서 좌우로

	// 짧은 출혈
	public static final int BLEED_TICKS = 60;            // 3초
	public static final int BLEED_INTERVAL = 10;
	public static final float BLEED_DAMAGE = 1.0F;

	// 패시브: 마무리 손질, 식재료
	public static final float EXECUTE_BELOW = 0.4F;
	public static final float EXECUTE_MULTIPLIER = 1.5F;
	public static final float BONUS_DROP_CHANCE = 0.5F;  // 식재료가 하나 더 나올 확률

	// 우클릭: 싹둑 패링
	public static final int PARRY_TICKS = 8;             // 0.4초
	public static final int PARRY_COOLDOWN = 40;         // 투사체를 자르면 바로 초기화
	public static final double PARRY_REACH = 3.0;
	public static final double COUNTER_RANGE = 3.2;
	public static final double COUNTER_ANGLE = 60.0;
	public static final float COUNTER_NEAR = 8.0F;       // 붙어 있는 적을 바로 베기
	public static final float COUNTER_TIMED = 14.0F;     // 공격을 받아치기

	// F: 거대 가위 일섬
	public static final double FINALE_RANGE = 6.5;
	public static final double FINALE_HALF_WIDTH = 3.0;
	public static final double FINALE_GATHER = 3.5;      // 적을 모으는 지점
	public static final int FINALE_PULL_START = 6;
	public static final int FINALE_CLOSE = 18;
	public static final int FINALE_STRIKE = 21;
	public static final int FINALE_END = 32;
	public static final float FINALE_DAMAGE = 26.0F;     // 방어구·보호 인챈트 무시
	public static final int FINALE_STUN = 30;
	public static final int FINALE_SLOW = 80;
	public static final int FINALE_COOLDOWN = 400;       // 20초
	public static final float FINALE_PROP_SIZE = 3.6F;   // 칼날 길이 약 5칸

	// 전용 인챈트 (레벨당 수치)
	public static final float EDGE_PIERCE = 1.0F;        // 예리한 날
	public static final float FINISH_MULTIPLIER = 0.15F; // 깔끔한 마무리
	public static final int QUICK_INTERVAL = 1;          // 빠른 가위질
	public static final int QUICK_PARRY = 8;
	public static final float GRAND_DAMAGE = 3.0F;       // 대재단
	public static final int GRAND_COOLDOWN = 40;

	private ShearsConfig() {
	}
}
