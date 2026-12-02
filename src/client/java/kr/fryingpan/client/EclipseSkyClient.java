package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/** 하늘의 실제 태양을 개기일식 태양(칠흑 원반 + 백은·황금 코로나)으로 그릴지와 그 크기 */
public final class EclipseSkyClient {
	public static final Identifier SUN = FryingPanMod.id("textures/environment/eclipse_sun.png");
	private static long endsAt;
	private static float scale = 1.0F;

	private EclipseSkyClient() {
	}

	static void set(int ticks, int scalePercent) {
		endsAt = ticks <= 0 ? 0L : Util.getMeasuringTimeMs() + ticks * 50L;
		scale = Math.max(0.5F, scalePercent / 100.0F);
	}

	public static boolean active() {
		return endsAt > Util.getMeasuringTimeMs();
	}

	/** 태양 크기 배율. 끝나기 직전 1초 동안 원래 크기로 줄어든다. */
	public static float scale() {
		long left = endsAt - Util.getMeasuringTimeMs();
		float fade = Math.min(1.0F, Math.max(0.0F, left / 1000.0F));
		return 1.0F + (scale - 1.0F) * fade;
	}
}
