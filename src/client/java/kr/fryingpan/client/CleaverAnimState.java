package kr.fryingpan.client;

import java.util.HashMap;
import java.util.Map;

import kr.fryingpan.CleaverAnim;
import net.minecraft.util.Util;

/** 플레이어마다 지금 하고 있는 중식도 모션 */
public final class CleaverAnimState {
	/** CleaverAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {420, 420, 650, 520, 1900};

	public record Play(int anim, long start) {
		/** 0 ~ 1. 끝났으면 1 이상 */
		public float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();

	private CleaverAnimState() {
	}

	static void start(int entityId, int anim) {
		if (anim >= CleaverAnim.SLASH && anim <= CleaverAnim.STORM) {
			PLAYS.put(entityId, new Play(anim, Util.getMeasuringTimeMs()));
			CleaverAnimations.play(entityId, anim);
		}
	}

	public static Play get(int entityId) {
		Play play = PLAYS.get(entityId);
		if (play != null && play.progress() >= 1.0F) {
			PLAYS.remove(entityId);
			return null;
		}
		return play;
	}

	static void clear() {
		PLAYS.clear();
	}
}
