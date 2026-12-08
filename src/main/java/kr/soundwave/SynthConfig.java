package kr.soundwave;

/** 스테이지 신디사이저의 수치 (시간은 틱, 20틱 = 1초) */
public final class SynthConfig {
	private SynthConfig() {
	}

	// 들고 다닐 때 좌클릭: 미니 건반 핑거링 (앞으로 곧게 날아가는 작은 음파 구슬탄)
	public static final int MINI_INTERVAL = 6;
	public static final double MINI_SPEED = 1.6;           // 틱마다 블록
	public static final int MINI_RANGE = 14;               // 날아가는 틱
	public static final double MINI_RADIUS = 1.3;
	public static final float MINI_DAMAGE = 4.0F;

	// 펼쳐서 좌클릭: 스타카토 리프 A4→C5→E5→A5, 4번째 음은 강화 구슬탄 (폭발 + 공명 2겹)
	public static final int LEAD_INTERVAL = 5;
	public static final int LEAD_KEEP = 40;
	public static final double LEAD_SPEED = 1.9;
	public static final int LEAD_RANGE = 12;
	public static final double LEAD_RADIUS = 1.5;
	public static final float LEAD_DAMAGE = 5.0F;
	public static final double POWER_RADIUS = 3.0;
	public static final float POWER_DAMAGE = 11.0F;

	// 우클릭 탭: 코드 스탭 (앞쪽 부채꼴로 구슬탄 5발 + 파티원 즉시 회복)
	public static final int TAP_TICKS = 5;
	public static final int STAB_COOLDOWN = 30;
	public static final int STAB_SHOTS = 5;
	public static final float STAB_SPREAD = 15.0F;         // 구슬탄 사이 각도 (도)
	public static final double STAB_RADIUS = 1.8;
	public static final float STAB_DAMAGE = 7.0F;

	// 우클릭 홀드: 글리산도 (둘레 적 둔화 + 공명) → 떼면 광역 충격파
	public static final int GLISS_INTERVAL = 4;
	public static final double GLISS_RADIUS = 6.0;
	public static final float GLISS_DAMAGE = 1.5F;
	public static final int DROP_COOLDOWN = 40;
	public static final double DROP_RADIUS = 7.5;
	public static final float DROP_DAMAGE = 10.0F;
	public static final float DROP_PER_PULSE = 0.15F;
	public static final float DROP_MAX_DAMAGE = 16.0F;
	public static final float DROP_KNOCKBACK = 1.6F;

	public static final double STAND_KNOCKBACK_RESISTANCE = 0.6;
	public static final int DEPLOY_COOLDOWN = 10;

	// 궁극기 [H]: 오버드라이브 신스 피날레 (synth_solo.ogg: 150bpm, 16분음표 = 2틱)
	public static final int SOLO_TICKS = 150;
	public static final int SOLO_COOLDOWN = 600;
	public static final int SOLO_RISE_END = 32;            // 솟아오르는 아르페지오
	public static final int SOLO_ARP_END = 96;             // 16분음표 아르페지오 + 반 마디마다 화음 스탭 (32·48·64·80)
	public static final int SOLO_RISER_END = 120;          // 라이저
	public static final int SOLO_FINALE = 124;             // 드롭: 앞으로 연쇄 폭발
	public static final double SOLO_RANGE = 10.0;
	public static final float SOLO_RISE_DAMAGE = 3.0F;
	public static final float SOLO_ARP_DAMAGE = 4.0F;
	public static final float SOLO_STAB_DAMAGE = 7.0F;
	public static final float SOLO_RISER_DAMAGE = 1.5F;
	public static final float SOLO_FINALE_DAMAGE = 14.0F;  // 둘레
	public static final float SOLO_CHAIN_DAMAGE = 10.0F;   // 앞으로 연쇄 폭발 하나마다
	public static final double SOLO_FINALE_RADIUS = 7.0;

	// 파티원 회복 (다른 악기와 같은 양)
	public static final float HEAL_NOTE = GuitarConfig.HEAL_NOTE;
	public static final float HEAL_GLISS = GuitarConfig.HEAL_CHUG;
	public static final float HEAL_BIG = GuitarConfig.HEAL_BIG;
	public static final float HEAL_STAB = 3.0F;
	public static final float HEAL_SOLO_BAR = GuitarConfig.HEAL_SOLO_BAR;
	public static final float HEAL_SOLO_FINALE = GuitarConfig.HEAL_SOLO_FINALE;
}
