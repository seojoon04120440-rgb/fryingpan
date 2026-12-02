package kr.fryingpan;

/** 톱니 빵칼 모션 번호 */
public final class BreadAnim {
	public static final int SWEEP_A = 0;  // 오른쪽에서 왼쪽으로 길게 썰기
	public static final int SWEEP_B = 1;  // 되돌려 썰기
	public static final int SAW = 2;      // 앞으로 파고들며 톱질
	public static final int SLICE = 3;    // 난도질 (F)
	public static final int FINISH = 4;   // 마무리 일격

	private BreadAnim() {
	}
}
