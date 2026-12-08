package kr.soundwave;

/** 알토 색소폰의 수치 (시간은 틱, 20틱 = 1초) */
public final class AltoSaxConfig {
	private AltoSaxConfig() {
	}

	// 좌클릭: 스타카토 브라스 샷 A4→C5→D5→E5, 앞으로 빠르고 경쾌한 하얀 구슬 (공명 스택). 4번째는 위로 튀는 둣(doit) 강화탄.
	public static final int STACCATO_INTERVAL = 5;
	public static final int STACCATO_KEEP = 40;
	public static final double STACCATO_SPEED = 2.1;
	public static final int STACCATO_RANGE = 11;
	public static final double STACCATO_RADIUS = 1.4;
	public static final float STACCATO_DAMAGE = 5.5F;
	public static final double DOIT_RADIUS = 2.6;
	public static final float DOIT_DAMAGE = 9.0F;

	// 우클릭 탭: 브라스 블래스트 (앞 가까이에 하얀 고리를 터뜨려 다가온 적을 세게 밀쳐 내고 파티원 즉시 회복)
	public static final int TAP_TICKS = 5;
	public static final int BLAST_COOLDOWN = 26;
	public static final double BLAST_AHEAD = 2.6;
	public static final double BLAST_RADIUS = 4.0;
	public static final float BLAST_DAMAGE = 6.0F;
	public static final float BLAST_KNOCKBACK = 1.9F;

	// 우클릭 홀드: 오버블로우 (숨을 몰아넣어 모은다) → 떼면 앞으로 꿰뚫으며 적을 밀어내는 하얀 선율 파동
	public static final int CHARGE_INTERVAL = 4;
	public static final int CHARGE_MAX = 10;
	public static final int WAVE_COOLDOWN = 30;
	public static final double WAVE_LENGTH = 8.0;
	public static final double WAVE_LENGTH_PER = 1.0;       // 가득이면 18블록
	public static final double WAVE_WIDTH = 1.7;
	public static final float WAVE_DAMAGE = 6.0F;
	public static final float WAVE_DAMAGE_PER = 1.2F;       // 가득이면 18
	public static final float WAVE_PUSH = 0.8F;
	public static final float WAVE_PUSH_PER = 0.1F;         // 가득이면 1.8

	// 궁극기 [H]: 알토 브라스 피날레 (alto_sax_solo.ogg: 150bpm, 16분음표 = 2틱)
	public static final int SOLO_TICKS = 150;
	public static final int SOLO_COOLDOWN = 600;
	public static final int SOLO_RIFF_END = 32;            // 엇박 리프: 4틱마다 좌우로 구슬
	public static final int SOLO_BEND_END = 64;            // 블루스 벤드: 8틱마다 큰 구슬 + 고리
	public static final int SOLO_RUN_END = 96;             // 16분음표 런: 2틱마다 적을 쫓아 연쇄로 터지는 구슬
	public static final int SOLO_TRILL_END = 120;          // 트릴: 좁혀 드는 고리
	public static final int SOLO_FINALE = 124;             // 알티시모: 큰 폭발 + 앞쪽 적마다 구슬
	public static final double SOLO_RANGE = 16.0;
	public static final float SOLO_ORB_DAMAGE = 5.0F;
	public static final float SOLO_BIG_DAMAGE = 8.0F;
	public static final float SOLO_FINALE_DAMAGE = 13.0F;

	// 파티원 회복 (다른 악기와 같은 양)
	public static final float HEAL_NOTE = GuitarConfig.HEAL_NOTE;
	public static final float HEAL_CHARGE = GuitarConfig.HEAL_CHUG;
	public static final float HEAL_BIG = GuitarConfig.HEAL_BIG;
	public static final float HEAL_BLAST = 3.0F;
	public static final float HEAL_SOLO_TICK = 1.0F;       // 솔로 내내 4틱마다
	public static final float HEAL_SOLO_BAR = GuitarConfig.HEAL_SOLO_BAR;
	public static final float HEAL_SOLO_FINALE = GuitarConfig.HEAL_SOLO_FINALE;
}
