package kr.fryingpan;

/** 백식의 해체도 모션 번호 */
public final class EclipseAnim {
	public static final int DRAW = 0;     // 백식 발도 일섬 (뽑아 긋고 납도)
	public static final int DRAW_ALT = 1; // 반대 방향 발도
	public static final int ARC = 2;      // 코로나 호 참격 (몸을 돌려 반달을 긋는다)
	public static final int FLASH = 3;    // 직시의 섬광
	public static final int LEAP = 4;     // 백야를 가르는 도약 발도
	public static final int VEIL = 5;     // 코로나의 열기 장막
	public static final int LID = 6;      // 검은 솥뚜껑의 낙하
	public static final int DESCENT = 7;  // 개기일식 강림
	public static final int FINALE = 8;   // 태양을 품은 백식의 만찬
	public static final int COUNT = 9;

	private EclipseAnim() {
	}
}
