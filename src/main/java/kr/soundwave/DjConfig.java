package kr.soundwave;

/** DJ 컨트롤러 & 런치패드의 수치 (시간은 틱, 20틱 = 1초) */
public final class DjConfig {
	private DjConfig() {
	}

	// 들고 다닐 때 좌클릭: 런치패드 샘플 샷 (앞으로 빠르고 경쾌한 하얀 구슬탄 + 공명)
	public static final int TAP_INTERVAL = 5;
	public static final double TAP_SPEED = 2.0;
	public static final int TAP_RANGE = 12;
	public static final double TAP_RADIUS = 1.3;
	public static final float TAP_DAMAGE = 4.5F;

	// 펼쳐서 좌클릭: 비트 루프 레이어링 (킥 → 킥+클랩 → 신스 찹 → 코드 샷), 4번째(루프 완성)는 강화 파동 + 공명 2겹
	public static final int PAD_INTERVAL = 5;
	public static final int PAD_KEEP = 40;
	public static final double PAD_SPEED = 2.0;
	public static final int PAD_RANGE = 12;
	public static final double PAD_RADIUS = 1.5;
	public static final float PAD_DAMAGE = 5.0F;
	public static final double LOOP_RADIUS = 3.2;
	public static final float LOOP_DAMAGE = 11.0F;

	// 우클릭 탭: 턴테이블 스크래치 (덱 둘레 앞쪽에 하얀 고리 파동: 다가온 적을 밀쳐 내고 파티원 즉시 회복)
	public static final int TAP_TICKS = 5;
	public static final int SCRATCH_COOLDOWN = 28;
	public static final double SCRATCH_RADIUS = 5.0;
	public static final float SCRATCH_DAMAGE = 6.0F;
	public static final float SCRATCH_KNOCKBACK = 1.7F;

	// 우클릭 홀드: 빌드업 (필터 스윕: 둘레 적을 끌어당기며 둔화 + 공명) → 떼면 비트 드롭 (대형 구슬 폭발)
	public static final int BUILD_INTERVAL = 4;
	public static final double BUILD_RADIUS = 7.0;
	public static final float BUILD_DAMAGE = 1.0F;
	public static final double BUILD_PULL = 0.22;        // 틱마다 블록 (맞은 반동 대신)
	public static final int DROP_COOLDOWN = 40;
	public static final double DROP_RADIUS = 7.5;
	public static final float DROP_DAMAGE = 10.0F;
	public static final float DROP_PER_PULSE = 0.15F;
	public static final float DROP_MAX_DAMAGE = 17.0F;
	public static final float DROP_KNOCKBACK = 1.5F;

	public static final double STAND_KNOCKBACK_RESISTANCE = 0.6;
	public static final int DEPLOY_COOLDOWN = 10;

	// 궁극기 [H]: 헤드라이너 라이브 드롭 (dj_solo.ogg: 150bpm, 4분음표 = 8틱)
	public static final int SOLO_TICKS = 150;
	public static final int SOLO_COOLDOWN = 600;
	public static final int SOLO_BEAT_END = 32;            // 비트: 박마다 둘레 고리, 엇박마다 큰 구슬
	public static final int SOLO_SCRATCH_END = 64;         // 스크래치: 2틱마다 앞쪽 적을 쫓는 구슬
	public static final int SOLO_LEAD_END = 96;            // 신스 리드: 4틱마다 연쇄 구슬 + 반 마디 큰 폭발
	public static final int SOLO_BUILD_END = 120;          // 빌드업: 좁혀 드는 고리 + 끌어당김
	public static final int SOLO_DROP = 124;               // 드롭: 거대한 폭발 + 앞으로 연쇄 폭발 + 박마다 쿵
	public static final double SOLO_RANGE = 12.0;
	public static final float SOLO_ORB_DAMAGE = 5.0F;
	public static final float SOLO_BIG_DAMAGE = 8.0F;
	public static final float SOLO_DROP_DAMAGE = 15.0F;
	public static final float SOLO_CHAIN_DAMAGE = 10.0F;

	// 파티원 회복 (다른 악기와 같은 양)
	public static final float HEAL_NOTE = GuitarConfig.HEAL_NOTE;
	public static final float HEAL_BUILD = GuitarConfig.HEAL_CHUG;
	public static final float HEAL_BIG = GuitarConfig.HEAL_BIG;
	public static final float HEAL_SCRATCH = 3.0F;
	public static final float HEAL_SOLO_TICK = 1.0F;
	public static final float HEAL_SOLO_BAR = GuitarConfig.HEAL_SOLO_BAR;
	public static final float HEAL_SOLO_FINALE = GuitarConfig.HEAL_SOLO_FINALE;
}
