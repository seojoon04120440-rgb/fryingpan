package kr.soundwave;

/** 3인칭 연주 동작 번호 (player_animations 의 파일 순서) */
public final class GuitarAnim {
	public static final int STRUM = 0;
	public static final int STRUM_BIG = 1;
	public static final int PINCH = 2;
	public static final int BEND = 3;
	public static final int SOLO = 4;
	public static final int COUNT = 5;
	public static final String[] NAMES = {"guitar_strum", "guitar_strum_big", "guitar_pinch", "guitar_bend", "guitar_solo"};

	private GuitarAnim() {
	}
}
