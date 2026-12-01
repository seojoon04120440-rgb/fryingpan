package kr.fryingpan;

/** 업소용 압력솥 모션 번호 */
public final class PressureAnim {
	public static final int BASH_SIDE = 0;     // 옆으로 휘두르는 뚜껑 배시
	public static final int BASH_OVERHEAD = 1; // 위에서 내려찍는 뚜껑 배시
	public static final int RELEASE = 2;       // 증기 분출
	public static final int OVERDRIVE = 3;     // 안전밸브 해제

	private PressureAnim() {
	}
}
