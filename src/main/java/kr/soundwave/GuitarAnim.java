package kr.soundwave;

/** 3인칭 연주 동작 번호 (player_animations 의 파일 순서) */
public final class GuitarAnim {
	public static final int STRUM = 0;
	public static final int STRUM_BIG = 1;
	public static final int PINCH = 2;
	public static final int BEND = 3;
	public static final int SOLO = 4;
	/** 자세히 보기 → 튜닝 → 한 번 치기 */
	public static final int INSPECT = 5;
	// 4현 헤비 베이스
	public static final int GROOVE = 6;
	public static final int GROOVE_BIG = 7;
	public static final int SLAP = 8;
	public static final int SUB_DROP = 9;
	public static final int BASS_SOLO = 10;
	public static final int BASS_INSPECT = 11;
	// 풀 드럼 세트
	public static final int CLASH = 12;
	public static final int KICK = 13;
	public static final int HIHAT = 14;
	public static final int SNARE = 15;
	public static final int CRASH = 16;
	public static final int CHOKE = 17;
	public static final int DRUM_SOLO = 18;
	public static final int DRUM_INSPECT = 19;
	// 스테이지 신디사이저 (SYNTH_LEAD ~ SYNTH_LEAD + 3: 리프 네 음)
	public static final int SYNTH_PRESS = 20;
	public static final int SYNTH_LEAD = 21;
	public static final int SYNTH_STAB = 25;
	public static final int SYNTH_DROP = 26;
	public static final int SYNTH_SOLO = 27;
	public static final int SYNTH_INSPECT = 28;
	// 콘서트 바이올린 (VIOLIN_SPICCATO ~ +3: 스피카토 네 음)
	public static final int VIOLIN_SPICCATO = 29;
	public static final int VIOLIN_PIZZ = 33;
	public static final int VIOLIN_RELEASE = 34;
	public static final int VIOLIN_SOLO = 35;
	public static final int VIOLIN_INSPECT = 36;
	// 알토 색소폰 (ALTO_STACCATO ~ +3: 스타카토 네 음)
	public static final int ALTO_STACCATO = 37;
	public static final int ALTO_BLAST = 41;
	public static final int ALTO_WAVE = 42;
	public static final int ALTO_SOLO = 43;
	public static final int ALTO_INSPECT = 44;
	// DJ 컨트롤러 & 런치패드 (DJ_PAD ~ +3: 비트 루프 네 번)
	public static final int DJ_TAP = 45;
	public static final int DJ_PAD = 46;
	public static final int DJ_SCRATCH = 50;
	public static final int DJ_DROP = 51;
	public static final int DJ_SOLO = 52;
	public static final int DJ_INSPECT = 53;
	// 보컬 (VOCAL_NOTE ~ +3: 스탠드 연타 네 음)
	public static final int VOCAL_SING = 54;
	public static final int VOCAL_NOTE = 55;
	public static final int VOCAL_SHOUT = 59;
	public static final int VOCAL_RELEASE = 60;
	public static final int VOCAL_SOLO = 61;
	public static final int VOCAL_INSPECT = 62;
	public static final int COUNT = 63;
	public static final String[] NAMES = {"guitar_strum", "guitar_strum_big", "guitar_pinch", "guitar_bend", "guitar_solo",
			"guitar_inspect", "bass_groove", "bass_groove_big", "bass_slap", "bass_drop", "bass_solo", "bass_inspect",
			"drum_clash", "drum_kick", "drum_hihat", "drum_snare", "drum_crash", "drum_choke", "drum_solo", "drum_inspect",
			"synth_press", "synth_lead_1", "synth_lead_2", "synth_lead_3", "synth_lead_4", "synth_stab", "synth_drop",
			"synth_solo", "synth_inspect", "violin_spiccato_1", "violin_spiccato_2", "violin_spiccato_3", "violin_spiccato_4",
			"violin_pizz", "violin_release", "violin_solo", "violin_inspect", "alto_staccato_1", "alto_staccato_2",
			"alto_staccato_3", "alto_staccato_4", "alto_blast", "alto_wave", "alto_solo", "alto_inspect", "dj_tap", "dj_pad_1",
			"dj_pad_2", "dj_pad_3", "dj_pad_4", "dj_scratch", "dj_drop", "dj_solo", "dj_inspect", "vocal_sing", "vocal_note_1",
			"vocal_note_2", "vocal_note_3", "vocal_note_4", "vocal_shout", "vocal_release", "vocal_solo", "vocal_inspect"};

	public static boolean inspect(int anim) {
		return anim == INSPECT || anim == BASS_INSPECT || anim == DRUM_INSPECT || anim == SYNTH_INSPECT
				|| anim == VIOLIN_INSPECT || anim == ALTO_INSPECT || anim == DJ_INSPECT
				|| anim == VOCAL_INSPECT;
	}

	private GuitarAnim() {
	}
}
