package kr.fryingpan.client;

import kr.fryingpan.HitFeelPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Util;
import net.minecraft.util.math.RotationAxis;

/** 타격이 들어갈 때 화면을 짧게 흔든다. 접근성의 "피해 기울임" 설정을 따른다. */
public final class ScreenShake {
	private static final float LENGTH = 220.0F;
	private static float strength;
	private static long start;

	private ScreenShake() {
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(HitFeelPayload.ID, (payload, context) -> add(payload.strength()));
	}

	private static void add(float amount) {
		long now = Util.getMeasuringTimeMs();
		float left = strength * Math.max(0.0F, 1.0F - (now - start) / LENGTH);
		strength = Math.min(3.0F, Math.max(left, amount));
		start = now;
	}

	public static void apply(MatrixStack matrices) {
		float passed = Util.getMeasuringTimeMs() - start;
		if (passed < 0.0F || passed >= LENGTH) {
			return;
		}
		float amount = strength * (1.0F - passed / LENGTH)
				* MinecraftClient.getInstance().options.getDamageTiltStrength().getValue().floatValue();
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) Math.sin(passed * 0.09) * amount * 1.4F));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) Math.sin(passed * 0.13) * amount * 0.9F));
	}
}
