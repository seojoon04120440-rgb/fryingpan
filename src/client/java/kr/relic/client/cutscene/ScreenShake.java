package kr.relic.client.cutscene;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

/**
 * 화면 흔들림 (카메라 각도만 흔든다: 조준은 그대로).
 * 세기는 접근성 설정의 '피해 기울임'(Damage Tilt)을 곱한다. 0% 면 꺼진다.
 */
public final class ScreenShake {
	private static float strength;
	private static int length;
	private static int age;

	private ScreenShake() {
	}

	/** 새 흔들림 (이미 더 센 흔들림이 있으면 그쪽을 유지) */
	public static void add(float power, int ticks) {
		float current = remaining(0);
		if (power >= current) {
			strength = power;
			length = Math.max(1, ticks);
			age = 0;
		}
	}

	public static void tick() {
		if (age < length) {
			age++;
		}
	}

	private static float remaining(float partial) {
		if (length <= 0 || age >= length) {
			return 0.0F;
		}
		float k = 1.0F - (age + partial) / length;
		return strength * k * k;
	}

	/** [yaw, pitch] 흔들림 (도). 없으면 null */
	@Nullable
	public static float[] offset(float partial) {
		float s = remaining(partial);
		if (s <= 0.001F) {
			return null;
		}
		double setting = MinecraftClient.getInstance().options.getDamageTiltStrength().getValue();
		s *= (float) setting;
		if (s <= 0.001F) {
			return null;
		}
		float t = (MinecraftClient.getInstance().world == null ? 0 : MinecraftClient.getInstance().world.getTime()) + partial;
		float amp = 4.5F * s;
		return new float[] {amp * MathHelper.sin(t * 2.9F) * 0.8F + amp * 0.4F * MathHelper.sin(t * 7.3F),
				amp * MathHelper.sin(t * 3.7F + 1.3F) * 0.6F};
	}
}
