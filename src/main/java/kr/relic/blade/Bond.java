package kr.relic.blade;

/**
 * 유대도: 검이 주인을 얼마나 인정하는가 (0~{@link #MAX}). 아이템의 BladeData.bond 에 저장된다.
 *
 * <pre>
 * 단계  이름   필요   효과
 *  0   적대     0   -
 *  1   경계   100   -
 *  2   인정   300   뒤에서 노리는 적을 미리 알려 줌
 *  3   신뢰   700   전투 데이터 +15%
 *  4   유대  1500   10분에 한 번 죽을 피해를 대신 막아 줌
 * </pre>
 * 대사 파일에서 "kill+3" 처럼 상황 뒤에 +단계를 붙이면 그 단계부터 나오는 대사가 된다.
 */
public final class Bond {
	public static final int MAX = 2000;
	public static final int[] TIERS = {0, 100, 300, 700, 1500};
	public static final String[] KO_NAMES = {"적대", "경계", "인정", "신뢰", "유대"};

	// 얻는 양
	public static final int KILL = 2;
	public static final int CRIT = 1;
	public static final int PARRY = 1;
	public static final int PERFECT_PARRY = 3;
	public static final int DASH_HIT = 1;
	public static final int ULT = 5;
	public static final int STYLE_S = 5;
	public static final int EVOLVE = 60;
	public static final int NAMED = 40;
	/** 1분 들고 있을 때마다 */
	public static final int HELD_MINUTE = 1;
	/** 위험(체력 30% 아래)에서 살아남아 절반 넘게 회복 */
	public static final int SURVIVED = 10;
	/** 검을 든 채 죽음 */
	public static final int DEATH = -25;

	/** 유대 4단계 생명 구원 재사용 (틱) */
	public static final int SAVE_COOLDOWN = 20 * 60 * 10;
	/** 인정 단계부터 뒤를 경고 */
	public static final int WARN_TIER = 2;
	public static final int XP_TIER = 3;
	public static final int SAVE_TIER = 4;

	private Bond() {
	}

	public static int tier(int bond) {
		int t = 0;
		for (int i = 0; i < TIERS.length; i++) {
			if (bond >= TIERS[i]) {
				t = i;
			}
		}
		return t;
	}

	/** 다음 단계까지의 진행 (0~1), 마지막 단계면 1 */
	public static float progress(int bond) {
		int t = tier(bond);
		if (t >= TIERS.length - 1) {
			return 1.0F;
		}
		return (bond - TIERS[t]) / (float) (TIERS[t + 1] - TIERS[t]);
	}
}
