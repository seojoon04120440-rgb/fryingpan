package kr.chainsaw;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;

/** 쓰레기통 각성 컷신의 시간표 (틱). 서버(소리·쓰레기통 들썩임)와 클라이언트(카메라·대사)가 함께 쓴다. */
public final class AwakeningScript {
	/** 컷신 전체 길이: 22초 */
	public static final int LENGTH = 440;
	/** 포치타가 짖는 때 */
	public static final int BARK = 22;
	/** 첫 심장 박동 */
	public static final int FIRST_BEAT = 150;
	/** 시동줄을 당기는 소리 */
	public static final int CORD = 372;
	/** 전기톱 시동 */
	public static final int REV = 380;
	/** 뚜껑이 터져 날아감 */
	public static final int BURST = 404;
	/** 박동이 빨라지며 끝나야 하는 때 */
	private static final int LAST_BEAT = 368;

	public static final IntList BEATS = new IntArrayList();

	static {
		float gap = 36.0F;
		float t = FIRST_BEAT;
		while (t <= LAST_BEAT) {
			BEATS.add(Math.round(t));
			t += gap;
			gap = Math.max(6.0F, gap * 0.84F); // 쿵... 쿵.. 쿵.쿵쿵쿵
		}
	}

	private AwakeningScript() {
	}

	public static boolean isBeat(int tick) {
		return BEATS.contains(tick);
	}

	/** 0~1: 가장 최근 박동에서 얼마나 지났는지에 따른 화면 맥박 세기 */
	public static float pulse(float tick) {
		float best = 0.0F;
		for (int i = 0; i < BEATS.size(); i++) {
			float since = tick - BEATS.getInt(i);
			if (since >= 0.0F && since < 10.0F) {
				best = Math.max(best, 1.0F - since / 10.0F);
			}
		}
		return best;
	}
}
