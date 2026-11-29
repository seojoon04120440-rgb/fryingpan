package kr.fryingpan.client;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.util.Util;

/** 지금 밀대를 휘두르는 중인 플레이어와 모션 진행도 */
public final class SpinState {
	private static final long DURATION_MS = 450L;
	private static final Map<Integer, Long> STARTED = new HashMap<>();

	public static void start(int entityId) {
		STARTED.put(entityId, Util.getMeasuringTimeMs());
	}

	/** 0~1. 휘두르는 중이 아니면 -1 */
	public static float progress(int entityId) {
		Long started = STARTED.get(entityId);
		if (started == null) {
			return -1.0F;
		}
		float progress = (Util.getMeasuringTimeMs() - started) / (float) DURATION_MS;
		if (progress >= 1.0F) {
			STARTED.remove(entityId);
			return -1.0F;
		}
		return progress;
	}

	private SpinState() {
	}
}
