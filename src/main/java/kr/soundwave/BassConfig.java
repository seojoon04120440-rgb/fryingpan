package kr.soundwave;

/** 4현 헤비 베이스의 수치 (시간은 틱, 20틱 = 1초) */
public final class BassConfig {
	private BassConfig() {
	}

	// 좌클릭: 그루브 베이스라인 E1→G1→A1→C2→D2→B1 (발밑 지면에서 터지는 음파 구슬 + 저주파 충격파)
	public static final int GROOVE_INTERVAL = 8;            // 0.4초
	public static final float GROOVE_DAMAGE = 6.0F;
	public static final double GROOVE_RADIUS = 3.4;
	public static final double GROOVE_FORWARD = 1.6;        // 몸 앞 몇 블록 지면에서 터지는지
	public static final float GROOVE_KNOCKBACK = 0.3F;
	public static final float SUB_DAMAGE = 15.0F;           // 6음을 다 친 뒤 첫 음: 초대형 서브 옥타브 파동
	public static final double SUB_RADIUS = 6.8;
	public static final float SUB_KNOCKBACK = 0.9F;
	public static final double SUB_LIFT = 0.45;

	// 그루브 콤보 (기타의 텐션과 같은 규칙)
	public static final int MAX_GROOVE = 10;
	public static final int GROOVE_KEEP = 60;
	public static final double GROOVE_RADIUS_STEP = 0.15;
	public static final float GROOVE_DAMAGE_STEP = 0.06F;

	// 패시브: 서브 진동 (둔화·공격 속도 저하·방어력 약화)
	public static final int VIBRATION_TICKS = 80;           // 4초
	public static final int VIBRATION_STRONG_TICKS = 120;   // 슬랩·서브 드롭: 6초, 더 강하게
	public static final double ARMOR_DOWN = -0.3;           // 방어력 -30%
	public static final double ARMOR_DOWN_STRONG = -0.5;    // 방어 깨짐 -50%
	public static final double ATTACK_SPEED_DOWN = -0.25;
	public static final double ATTACK_SPEED_DOWN_STRONG = -0.4;

	// 합주 공명 폭발: 다른 악기가 남긴 공명 스택이 있는 적을 베이스로 치면 스택이 광역으로 터진다
	public static final double ENSEMBLE_RADIUS = 2.6;
	public static final float ENSEMBLE_PER_STACK = 3.0F;    // 스택당 (방어구 무시)

	// 우클릭 탭: 슬랩 & 팝
	public static final int TAP_TICKS = 5;
	public static final int SLAP_COOLDOWN = 16;
	public static final double SLAP_DISTANCE = 3.4;
	public static final double SLAP_RADIUS = 3.0;
	public static final float SLAP_DAMAGE = 10.0F;
	public static final float SLAP_KNOCKBACK = 0.8F;

	// 우클릭 홀드: 슬랩 연타 파동 (주변 적을 끌어당긴다) → 떼면 서브 드롭
	public static final int PULSE_INTERVAL = 4;
	public static final double PULSE_RANGE = 6.0;
	public static final float PULSE_DAMAGE = 2.5F;
	public static final double PULSE_PULL = 0.32;
	public static final double DROP_RADIUS = 6.0;
	public static final float DROP_DAMAGE = 12.0F;
	public static final float DROP_KNOCKBACK = 1.3F;
	public static final double DROP_LIFT = 0.75;
	public static final int DROP_COOLDOWN = 30;

	// 궁극기 [H]: 딥 그루브 - 심장 박동 공명 (bass_slap_solo.ogg 와 박자를 맞춘다: 150bpm, 반 마디 = 16틱)
	public static final int SOLO_TICKS = 140;
	public static final int SOLO_COOLDOWN = 600;
	public static final int SOLO_HALF_BAR = 16;
	public static final int SOLO_DUB = 6;                   // 심장 박동 두 번째 "쿵"
	public static final int SOLO_GROOVE_END = 96;           // 여기까지 심장 박동 그루브
	public static final int SOLO_TAP_END = 112;             // 태핑 런
	public static final int SOLO_FINALE = 116;              // 초저음 피날레
	public static final double SOLO_RANGE = 10.0;
	public static final float SOLO_LUB_DAMAGE = 9.0F;
	public static final float SOLO_DUB_DAMAGE = 6.0F;
	public static final float SOLO_POP_DAMAGE = 4.0F;
	public static final float SOLO_TAP_DAMAGE = 3.0F;
	public static final float SOLO_FINALE_DAMAGE = 30.0F;
	public static final double SOLO_FINALE_RADIUS = 9.0;

	// 파티원 회복 (기타와 같은 양)
	public static final float HEAL_NOTE = GuitarConfig.HEAL_NOTE;
	public static final float HEAL_PULSE = GuitarConfig.HEAL_CHUG;
	public static final float HEAL_BIG = GuitarConfig.HEAL_BIG;
	public static final float HEAL_SOLO_BAR = GuitarConfig.HEAL_SOLO_BAR;
	public static final float HEAL_SOLO_FINALE = GuitarConfig.HEAL_SOLO_FINALE;
}
