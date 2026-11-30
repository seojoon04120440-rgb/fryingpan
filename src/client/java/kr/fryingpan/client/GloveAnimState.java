package kr.fryingpan.client;

import java.util.HashMap;
import java.util.Map;

import kr.fryingpan.GloveAnim;
import net.minecraft.util.Util;

/** 플레이어마다 지금 하고 있는 장갑 모션. 위빙·받기는 주먹 모션 위에 겹쳐진다. */
public final class GloveAnimState {
	public record Play(int anim, long start) {
		/** 0 ~ 1. 끝났으면 1 이상 */
		public float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) GloveData.DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> MAIN = new HashMap<>();
	private static final Map<Integer, Play> EXTRA = new HashMap<>();

	private GloveAnimState() {
	}

	static void start(int entityId, int anim) {
		if (anim == GloveAnim.STOP) {
			MAIN.remove(entityId);
			EXTRA.remove(entityId);
		} else if (anim >= 0 && anim < GloveData.DURATION.length) {
			// 난타 중에 맞아도 난타 모션은 끊지 않는다. (1인칭은 위빙이 겹쳐 보인다)
			boolean rushing = anim != GloveAnim.RUSH && isRushing(entityId);
			Play play = new Play(anim, Util.getMeasuringTimeMs());
			if (GloveData.ADDITIVE[anim]) {
				EXTRA.put(entityId, play);
			} else if (!rushing) {
				MAIN.put(entityId, play);
			}
			if (rushing) {
				return;
			}
		} else {
			return;
		}
		GloveAnimations.play(entityId, anim);
	}

	public static Play main(int entityId) {
		return active(MAIN, entityId);
	}

	public static Play extra(int entityId) {
		return active(EXTRA, entityId);
	}

	public static boolean isRushing(int entityId) {
		Play play = main(entityId);
		return play != null && play.anim() == GloveAnim.RUSH && play.progress() < 0.9F;
	}

	static void clear() {
		MAIN.clear();
		EXTRA.clear();
	}

	private static Play active(Map<Integer, Play> map, int entityId) {
		Play play = map.get(entityId);
		if (play != null && play.progress() >= 1.0F) {
			map.remove(entityId);
			return null;
		}
		return play;
	}
}
