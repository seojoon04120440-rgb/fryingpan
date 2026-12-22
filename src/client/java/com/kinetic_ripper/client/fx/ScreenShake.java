package com.kinetic_ripper.client.fx;

import com.kinetic_ripper.client.ClientRipperState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public final class ScreenShake {
	private static float amount;
	private static float previous;

	private ScreenShake() {
	}

	public static void add(float strength) {
		amount = Math.min(1.6f, Math.max(amount, strength));
	}

	public static void tick() {
		previous = amount;
		amount = amount < 0.02f ? 0f : amount * 0.68f;
	}

	public static void apply(MatrixStack matrices, float tickDelta) {
		float a = MathHelper.lerp(tickDelta, previous, amount);
		if (a <= 0.01f) {
			return;
		}
		float t = ClientRipperState.now();
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(t * 3.7f) * a * 1.5f));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(MathHelper.sin(t * 4.9f + 1f) * a * 0.9f));
	}
}
