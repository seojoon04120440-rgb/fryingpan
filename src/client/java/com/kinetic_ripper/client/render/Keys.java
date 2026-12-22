package com.kinetic_ripper.client.render;

import net.minecraft.util.math.MathHelper;

/** (시간, 값) 쌍을 부드럽게 잇는 작은 키프레임 함수. */
final class Keys {
	private Keys() {
	}

	static float at(float t, float... k) {
		if (t <= k[0]) {
			return k[1];
		}
		for (int i = 2; i < k.length; i += 2) {
			if (t <= k[i]) {
				float f = (t - k[i - 2]) / Math.max(1.0e-4f, k[i] - k[i - 2]);
				f = f * f * (3f - 2f * f);
				return MathHelper.lerp(f, k[i - 1], k[i + 1]);
			}
		}
		return k[k.length - 1];
	}
}
