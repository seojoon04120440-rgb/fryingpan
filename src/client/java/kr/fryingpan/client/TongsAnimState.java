package kr.fryingpan.client;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.util.Util;

/** 지금 재생 중인 집게 모션 (뒤집기, 패대기, 던지기) */
public final class TongsAnimState {
	private static final long DURATION_MS = 420L;
	private static final Map<Integer, long[]> STARTED = new HashMap<>();

	public static void start(int entityId, int anim) {
		STARTED.put(entityId, new long[] {Util.getMeasuringTimeMs(), anim});
	}

	/** 0~1. 재생 중이 아니면 -1 */
	public static float progress(int entityId) {
		long[] started = STARTED.get(entityId);
		if (started == null) {
			return -1.0F;
		}
		float progress = (Util.getMeasuringTimeMs() - started[0]) / (float) DURATION_MS;
		if (progress >= 1.0F) {
			STARTED.remove(entityId);
			return -1.0F;
		}
		return progress;
	}

	public static int anim(int entityId) {
		long[] started = STARTED.get(entityId);
		return started == null ? -1 : (int) started[1];
	}

	private TongsAnimState() {
	}
}
