package kr.fryingpan;

/** 튀김 바스켓 모션 번호 */
public final class BasketAnim {
	public static final int SCOOP = 0;    // 아래에서 위로 건져 올리기
	public static final int DIP = 1;      // 한 번 담갔다가 건져 올리기 (번갈아)
	public static final int SPLATTER = 2; // 기름 튀기기
	public static final int HAUL = 3;     // 대형 튀김 건지기

	private BasketAnim() {
	}
}
