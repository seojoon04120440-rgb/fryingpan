package kr.soundwave;

/** 콘서트 바이올린의 수치 (시간은 틱, 20틱 = 1초) */
public final class ViolinConfig {
	private ViolinConfig() {
	}

	// 좌클릭: 스피카토 D5→F#5→A5→D6, 앞으로 곧고 빠르게 날아가는 하얀 음파 구슬탄 (공명 스택). 4번째는 강화탄.
	public static final int SPICCATO_INTERVAL = 5;
	public static final int SPICCATO_KEEP = 40;
	public static final double SPICCATO_SPEED = 2.6;        // 틱마다 블록 (빠르고 곧다)
	public static final int SPICCATO_RANGE = 9;             // 날아가는 틱 (약 23블록)
	public static final double SPICCATO_RADIUS = 1.1;
	public static final float SPICCATO_DAMAGE = 5.0F;
	public static final double ACCENT_RADIUS = 2.2;
	public static final float ACCENT_DAMAGE = 9.0F;

	// 우클릭 탭: 피치카토 (앞 근~중거리에 하얀 고리 음파가 터진다, 넉백 + 파티원 즉시 회복)
	public static final int TAP_TICKS = 5;
	public static final int PIZZ_COOLDOWN = 24;
	public static final double PIZZ_AHEAD = 4.5;            // 터지는 곳 (블록 앞)
	public static final double PIZZ_RADIUS = 3.5;
	public static final float PIZZ_DAMAGE = 7.0F;
	public static final float PIZZ_KNOCKBACK = 1.3F;

	// 우클릭 홀드: 레가토 크레셴도 (에너지를 모은다) → 떼면 앞으로 곧게 적을 꿰뚫는 하얀 선율 파동
	public static final int CHARGE_INTERVAL = 4;
	public static final int CHARGE_MAX = 10;                // 모으는 단계 (40틱이면 가득)
	public static final int RELEASE_COOLDOWN = 30;
	public static final double BEAM_LENGTH = 10.0;          // 모은 게 없을 때
	public static final double BEAM_LENGTH_PER = 1.2;       // 단계마다 더 멀리 (가득이면 22블록)
	public static final double BEAM_WIDTH = 1.3;
	public static final float BEAM_DAMAGE = 7.0F;
	public static final float BEAM_DAMAGE_PER = 1.3F;       // 가득이면 20

	// 궁극기 [H]: 파가니니 카덴차 (violin_solo.ogg: 150bpm, 32분음표 = 1틱, 16분음표 = 2틱)
	public static final int SOLO_TICKS = 150;
	public static final int SOLO_COOLDOWN = 600;
	public static final int SOLO_RUN_END = 32;              // 솟구치는 음계 런: 4틱마다 유도 구슬
	public static final int SOLO_ARP_END = 96;              // 아르페지오: 2틱마다 유도 구슬, 반 마디(16틱)마다 겹음 고리
	public static final int SOLO_TRILL_END = 120;           // 트릴: 둘레 고리 + 지속 회복
	public static final int SOLO_FINALE = 124;              // 최고음: 앞쪽 적 모두에게 유도 구슬 + 큰 폭발
	public static final double SOLO_RANGE = 16.0;
	public static final float SOLO_ORB_DAMAGE = 5.0F;
	public static final float SOLO_CHAIN_DAMAGE = 4.0F;    // 터지면 옆 적에게 옮겨 붙는 연쇄 폭발
	public static final int SOLO_CHAIN_JUMPS = 2;
	public static final double SOLO_CHAIN_RANGE = 5.0;
	public static final float SOLO_FINALE_DAMAGE = 12.0F;

	// 파티원 회복 (다른 악기와 같은 양)
	public static final float HEAL_NOTE = GuitarConfig.HEAL_NOTE;
	public static final float HEAL_CHARGE = GuitarConfig.HEAL_CHUG;
	public static final float HEAL_BIG = GuitarConfig.HEAL_BIG;
	public static final float HEAL_PIZZ = 3.0F;
	public static final float HEAL_SOLO_TRILL = 1.0F;       // 솔로 중 4틱마다 (트릴 구간은 2틱마다)
	public static final float HEAL_SOLO_BAR = GuitarConfig.HEAL_SOLO_BAR;
	public static final float HEAL_SOLO_FINALE = GuitarConfig.HEAL_SOLO_FINALE;
}
