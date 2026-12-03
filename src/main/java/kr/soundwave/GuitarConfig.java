package kr.soundwave;

/** 디스토션 일렉기타의 수치 (시간은 틱, 20틱 = 1초) */
public final class GuitarConfig {
	private GuitarConfig() {
	}

	// 좌클릭: 파워코드 프로그레션
	public static final int CHORD_INTERVAL = 8;            // 0.4초
	public static final float CHORD_DAMAGE = 7.0F;
	public static final double CHORD_RADIUS = 3.0;          // 음파 구슬 폭발 반경
	public static final double CHORD_DISTANCE = 3.2;        // 시선 앞 몇 블록에서 터지는지
	public static final float CHORD_KNOCKBACK = 0.55F;
	public static final float OCTAVE_DAMAGE = 16.0F;        // 사이클 완성 뒤 첫 코드 (초대형 옥타브 구체)
	public static final double OCTAVE_RADIUS = 6.5;
	public static final float OCTAVE_KNOCKBACK = 1.2F;

	// 연주 텐션 (콤보)
	public static final int MAX_TENSION = 10;
	public static final int TENSION_KEEP = 60;              // 3초 안에 다음 코드를 치면 이어진다
	public static final double TENSION_RADIUS = 0.15;       // 1당 반경 +0.15
	public static final float TENSION_DAMAGE = 0.06F;       // 1당 피해 +6%

	// 공명 (패시브)
	public static final int MAX_RESONANCE = 5;
	public static final int RESONANCE_TIME = 120;           // 6초
	public static final int RESONANCE_SLOW_AT = 3;          // 3스택부터 둔화
	public static final float RESONANCE_BURST = 4.0F;       // 터질 때 스택당 피해 (방어구 무시)

	// 우클릭 탭: 피치 하모닉스
	public static final int TAP_TICKS = 5;                  // 이보다 짧게 누르면 탭
	public static final int PINCH_COOLDOWN = 16;            // 0.8초
	public static final double PINCH_SPEED = 1.6;           // 틱당 블록
	public static final int PINCH_RANGE = 15;               // 틱 (약 24블록)
	public static final float PINCH_DAMAGE = 9.0F;
	public static final double PINCH_RADIUS = 2.2;

	// 우클릭 홀드: 팜 뮤트 찹찹 리프 → 떼면 초크 벤딩
	public static final int CHUG_INTERVAL = 4;              // 0.2초마다 "찹!"
	public static final float CHUG_DAMAGE = 3.0F;
	public static final double CHUG_RADIUS = 1.6;
	public static final double CHUG_REACH = 5.5;
	public static final double CHOKE_RANGE = 10.0;          // 떼는 순간 이 안의 공명 스택이 한꺼번에 터진다
	public static final int CHOKE_COOLDOWN = 30;

	// 궁극기 [H]: 오버드라이브 솔로 (overdrive_solo.ogg 와 박자를 맞춘다: 150bpm, 8분음표 = 4틱)
	public static final int SOLO_TICKS = 140;
	public static final int SOLO_COOLDOWN = 600;            // 30초 (발동부터)
	public static final int SOLO_BEAT = 4;
	public static final int SOLO_SHRED_END = 97;            // 여기까지 속주
	public static final int SOLO_DIVE_END = 116;            // 다이브 봄
	public static final int SOLO_FINALE = 116;              // 피날레 풀 코드
	public static final double SOLO_RANGE = 10.0;
	public static final float SOLO_BEAT_DAMAGE = 5.0F;
	public static final float SOLO_DOWNBEAT_DAMAGE = 9.0F;
	public static final float SOLO_FINALE_DAMAGE = 30.0F;
	public static final double SOLO_FINALE_RADIUS = 9.0;

	// 파티원 회복 (연주를 들은 24블록 안의 파티원, 같은 사람은 0.4초에 한 번)
	public static final float HEAL_NOTE = 1.0F;        // 파워코드·하모닉스·튜닝 (반 칸)
	public static final float HEAL_CHUG = 0.5F;
	public static final float HEAL_BIG = 2.0F;         // 초크 벤딩·체크 스트로크 (한 칸)
	public static final float HEAL_SOLO_BAR = 2.0F;    // 솔로 마디마다
	public static final float HEAL_SOLO_FINALE = 8.0F; // 솔로 피날레 (네 칸)
}
