package kr.soundwave;

/** 보컬 (스테이지 마이크) 의 수치 (시간은 틱, 20틱 = 1초). 일렉기타·베이스보다 넓은 중·원거리 광역. */
public final class VocalConfig {
	private VocalConfig() {
	}

	// 들고 다닐 때 좌클릭: 앞으로 넓게 퍼지는 하얀 구슬 셋 (부채꼴) + 공명
	public static final int SING_INTERVAL = 6;
	public static final int SING_SHOTS = 3;
	public static final float SING_SPREAD = 14.0F;
	public static final double SING_SPEED = 1.9;
	public static final int SING_RANGE = 12;
	public static final double SING_RADIUS = 1.8;
	public static final float SING_DAMAGE = 4.0F;

	// 스탠드에서 좌클릭: 음계가 이어지는 보컬 연타 (넓은 부채꼴 구슬), 4타째는 앞쪽 광역 강화 폭발 + 공명 2겹
	public static final int NOTE_INTERVAL = 5;
	public static final int NOTE_KEEP = 40;
	public static final int NOTE_SHOTS = 3;
	public static final float NOTE_SPREAD = 16.0F;
	public static final double NOTE_SPEED = 2.0;
	public static final int NOTE_RANGE = 12;
	public static final double NOTE_RADIUS = 1.9;
	public static final float NOTE_DAMAGE = 4.5F;
	public static final double FINALE_AHEAD = 7.0;
	public static final double FINALE_RADIUS = 5.0;
	public static final float FINALE_DAMAGE = 10.0F;

	// 우클릭 탭: 샤우트 (둘레 넓은 반경 하얀 고리: 밀쳐 내기 + 파티원 즉시 회복)
	public static final int TAP_TICKS = 5;
	public static final int SHOUT_COOLDOWN = 30;
	public static final double SHOUT_RADIUS = 7.0;
	public static final float SHOUT_DAMAGE = 6.0F;
	public static final float SHOUT_KNOCKBACK = 1.6F;

	// 우클릭 홀드: 하이노트 (앞쪽 넓게 공명을 쌓으며 에너지 모으기) → 떼면 앞쪽 넓은 폭을 휩쓰는 파동 (선 셋)
	public static final int HIGH_INTERVAL = 4;
	public static final double HIGH_RADIUS = 9.0;
	public static final float HIGH_DAMAGE = 1.0F;
	public static final int HIGH_MAX = 10;
	public static final int RELEASE_COOLDOWN = 36;
	public static final double RELEASE_LENGTH = 12.0;
	public static final double RELEASE_LENGTH_PER = 1.0;   // 가득이면 22블록
	public static final double RELEASE_WIDTH = 2.2;
	public static final float RELEASE_SPREAD = 22.0F;      // 세 줄 사이 각도
	public static final float RELEASE_DAMAGE = 6.0F;
	public static final float RELEASE_DAMAGE_PER = 1.0F;

	public static final double STAND_KNOCKBACK_RESISTANCE = 0.6;
	public static final int DEPLOY_COOLDOWN = 10;

	// 궁극기 [H]: 심포닉 보컬 피날레 (vocal_solo.ogg: 150bpm, 4분음표 = 8틱)
	public static final int SOLO_TICKS = 150;
	public static final int SOLO_COOLDOWN = 600;
	public static final int SOLO_CHOIR_END = 32;           // 코러스 + 비트박스: 박마다 넓은 고리, 엇박 큰 구슬
	public static final int SOLO_VERSE_END = 64;           // 리드 선율 앞 절반: 2틱마다 앞쪽 적을 쫓는 구슬
	public static final int SOLO_MELODY_END = 96;          // 리드 선율 뒤 절반: 4틱마다 연쇄 구슬 + 반 마디 큰 폭발
	public static final int SOLO_RUN_END = 120;            // 멜리스마 런: 2틱마다 구슬
	public static final int SOLO_FINALE = 124;             // 최고음: 거대한 폭발 + 넓은 영역 연쇄 폭발
	public static final double SOLO_RANGE = 18.0;
	public static final float SOLO_ORB_DAMAGE = 5.0F;
	public static final float SOLO_BIG_DAMAGE = 8.0F;
	public static final float SOLO_FINALE_DAMAGE = 14.0F;
	public static final float SOLO_CHAIN_DAMAGE = 10.0F;

	// 파티원 회복
	public static final float HEAL_NOTE = GuitarConfig.HEAL_NOTE;
	public static final float HEAL_HIGH = GuitarConfig.HEAL_CHUG;
	public static final float HEAL_BIG = GuitarConfig.HEAL_BIG;
	public static final float HEAL_SHOUT = 3.0F;
	public static final float HEAL_SOLO_TICK = 1.0F;
	public static final float HEAL_SOLO_BAR = GuitarConfig.HEAL_SOLO_BAR;
	public static final float HEAL_SOLO_FINALE = GuitarConfig.HEAL_SOLO_FINALE;
}
