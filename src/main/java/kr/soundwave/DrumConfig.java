package kr.soundwave;

/** 풀 드럼 세트의 수치 (시간은 틱, 20틱 = 1초) */
public final class DrumConfig {
	private DrumConfig() {
	}

	// 이동 중: 두 스틱 맞부딪치기 (가까운 박자 파동)
	public static final int CLASH_INTERVAL = 8;
	public static final float CLASH_DAMAGE = 4.0F;
	public static final double CLASH_DISTANCE = 1.8;
	public static final double CLASH_RADIUS = 2.5;
	public static final float CLASH_KNOCKBACK = 0.25F;

	// 앉아서 좌클릭 그루브: 킥 → 하이햇 → 스네어 → 하이햇 (8비트, 0.25초마다)
	public static final int BEAT_INTERVAL = 5;
	public static final int GROOVE_KEEP = 40;               // 2초 안에 다음 박을 치지 않으면 처음 박부터
	public static final float KICK_DAMAGE = 5.0F;
	public static final double KICK_LENGTH = 7.0;           // 앞으로 지면을 타고 나가는 충격파 길이
	public static final double KICK_WIDTH = 1.6;
	public static final float KICK_KNOCKBACK = 0.45F;
	public static final float HIHAT_DAMAGE = 2.0F;
	public static final double HIHAT_RADIUS = 2.6;
	public static final float SNARE_DAMAGE = 5.0F;
	public static final double SNARE_RADIUS = 3.2;
	public static final float SNARE_KNOCKBACK = 1.2F;

	// 우클릭 탭: 크래시 브레이크
	public static final int TAP_TICKS = 5;
	public static final int CRASH_COOLDOWN = 30;
	public static final double CRASH_RADIUS = 5.5;
	public static final float CRASH_DAMAGE = 8.0F;
	public static final float CRASH_KNOCKBACK = 1.6F;

	// 우클릭 홀드: 드럼 롤 (주변 적 둔화 + 공명 스택) → 떼면 더블 킥 & 심벌 초크
	public static final int ROLL_INTERVAL = 4;
	public static final double ROLL_RADIUS = 5.0;
	public static final float ROLL_DAMAGE = 1.5F;
	public static final int ROLL_SLOW_TICKS = 30;
	public static final int CHOKE_COOLDOWN = 40;
	public static final double CHOKE_RADIUS = 7.0;
	public static final float CHOKE_DAMAGE = 10.0F;
	public static final float CHOKE_PER_ROLL = 0.15F;       // 롤을 오래 칠수록 (롤 한 박마다) 피해 +
	public static final float CHOKE_MAX_DAMAGE = 16.0F;
	public static final float CHOKE_KNOCKBACK = 1.8F;

	// 패시브 템포 마스터: 북을 칠 때마다 들은 파티원(과 자신)에게 이동·공격 속도
	public static final int TEMPO_TICKS = 60;
	public static final int TEMPO_GAP = 20;

	// 앉아 있는 동안: 피해 감소(저항 I) + 넉백 저항
	public static final double SEAT_KNOCKBACK_RESISTANCE = 0.6;
	public static final int DEPLOY_COOLDOWN = 10;

	// 궁극기 [H]: 썬더 비트 (drum_solo.ogg 와 박자를 맞춘다: 150bpm, 4분음표 = 8틱)
	// 카운트인 1-2-3-4 (박마다 커지는 고리, 맞은 적에게 박자 표식) → 4비트 그루브: 매 박 킥이 땅을 타고 퍼지는 충격파,
	// 2·4박 스네어에 표식 달린 적이 터진다 → 스네어 롤로 끌어당김 → 드롭
	public static final int SOLO_TICKS = 150;
	public static final int SOLO_COOLDOWN = 600;
	public static final int SOLO_BEAT = 8;
	public static final int SOLO_COUNT_END = 32;            // 카운트인 (0, 8, 16, 24)
	public static final int SOLO_GROOVE_END = 96;           // 그루브 (32~95, 크래시 32·64)
	public static final int SOLO_ROLL_END = 120;            // 스네어 롤 크레셴도
	public static final int SOLO_FINALE = 124;              // 드롭
	public static final int SOLO_WAVE_TICKS = 6;            // 킥 충격파가 끝까지 퍼지는 시간
	public static final double SOLO_RANGE = 10.0;
	public static final float SOLO_COUNT_DAMAGE = 3.0F;
	public static final float SOLO_KICK_DAMAGE = 5.0F;
	public static final float SOLO_SNARE_DAMAGE = 7.0F;
	public static final float SOLO_CRASH_DAMAGE = 9.0F;
	public static final float SOLO_ROLL_DAMAGE = 1.5F;
	public static final float SOLO_FINALE_DAMAGE = 28.0F;
	public static final double SOLO_FINALE_RADIUS = 10.0;

	// 파티원 회복 (기타·베이스와 같은 양)
	public static final float HEAL_NOTE = GuitarConfig.HEAL_NOTE;
	public static final float HEAL_ROLL = GuitarConfig.HEAL_CHUG;
	public static final float HEAL_BIG = GuitarConfig.HEAL_BIG;
	public static final float HEAL_CRASH = 3.0F;            // 크래시 브레이크: 즉시 추가 회복 (간격 무시)
	public static final float HEAL_SOLO_BAR = GuitarConfig.HEAL_SOLO_BAR;
	public static final float HEAL_SOLO_FINALE = GuitarConfig.HEAL_SOLO_FINALE;
}
