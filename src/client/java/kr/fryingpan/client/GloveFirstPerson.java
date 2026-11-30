package kr.fryingpan.client;

import kr.fryingpan.GloveAnim;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** 1인칭: 장갑을 낀 양팔. 자세와 주먹 모션을 직접 계산해서 그린다. */
public final class GloveFirstPerson {
	private static final float SCALE = 0.9F;
	private static final long BLEND_MS = 70L;

	private static final float[] shown = GloveData.IDLE.clone();
	private static final float[] blendFrom = GloveData.IDLE.clone();
	private static GloveAnimState.Play seen;
	private static long blendStart;
	private static long lastFrame;
	private static long raisedAt;
	private static long lastPunch;
	private static float guard;

	private GloveFirstPerson() {
	}

	public static void render(AbstractClientPlayerEntity player, float tickDelta, float swingProgress,
			MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		if (player.isInvisible()) {
			return;
		}
		long now = Util.getMeasuringTimeMs();
		long passed = now - lastFrame;
		lastFrame = now;
		if (passed > 200L) { // 방금 꺼내 들었다: 아래에서 올라온다.
			raisedAt = now;
			guard = 0.0F;
			System.arraycopy(GloveData.IDLE, 0, shown, 0, shown.length);
			passed = 0L;
		}

		if (player.isUsingItem()) {
			guard = Math.max(guard, MathHelper.clamp((player.getItemUseTime() + tickDelta) / 3.0F, 0.0F, 1.0F));
		} else {
			guard = Math.max(0.0F, guard - passed / 150.0F);
		}
		float[] pose = new float[12];
		for (int i = 0; i < 12; i++) {
			pose[i] = MathHelper.lerp(guard, GloveData.IDLE[i], GloveData.GUARD[i]);
		}

		GloveAnimState.Play main = GloveAnimState.main(player.getId());
		if (main != seen) {
			seen = main;
			blendStart = now;
			System.arraycopy(shown, 0, blendFrom, 0, shown.length);
		}
		if (main != null) {
			lastPunch = now;
			sample(main.anim(), main.progress(), pose);
		} else if (swingProgress > 0.0F && now - lastPunch > 400L) {
			// 블록을 캘 때는 오른손으로 짧게 두드린다.
			float jab = MathHelper.sin(swingProgress * MathHelper.PI);
			pose[0] -= 0.18F * jab;
			pose[1] += 0.1F * jab;
			pose[2] -= 0.28F * jab;
			pose[3] -= 10.0F * jab;
		}
		float blend = MathHelper.clamp((now - blendStart) / (float) BLEND_MS, 0.0F, 1.0F);
		for (int i = 0; i < 12; i++) {
			pose[i] = MathHelper.lerp(blend, blendFrom[i], pose[i]);
			shown[i] = pose[i];
		}

		GloveAnimState.Play extra = GloveAnimState.extra(player.getId());
		if (extra != null) {
			float[] add = new float[12];
			sample(extra.anim(), extra.progress(), add);
			for (int i = 0; i < 12; i++) {
				pose[i] += add[i];
			}
		}

		float breath = (player.age + tickDelta) * 0.09F;
		pose[1] += MathHelper.sin(breath) * 0.007F;
		pose[7] += MathHelper.sin(breath + 1.7F) * 0.007F;
		float raise = MathHelper.clamp((now - raisedAt) / 220.0F, 0.0F, 1.0F);
		float lower = (1.0F - raise) * (1.0F - raise) * 0.5F;

		boolean slim = player.getSkinTextures().model() == SkinTextures.Model.SLIM;
		for (int side = 0; side < 2; side++) {
			boolean right = side == 0;
			int i = side * 6;
			matrices.push();
			matrices.translate(pose[i], pose[i + 1] - lower, pose[i + 2]);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(pose[i + 4]));
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pose[i + 3]));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(pose[i + 5]));
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90.0F));
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F));
			matrices.scale(SCALE, SCALE, SCALE);
			// 손의 중심이 자세 위치에 오도록
			matrices.translate(-GloveRenderer.armX(-1.0F, right, slim) / 16.0F, -9.5F / 16.0F, 0.0F);

			RenderLayer skin = RenderLayer.getEntityTranslucent(player.getSkinTextures().texture());
			GloveRenderer.drawUpperArm(matrices, vertexConsumers.getBuffer(skin), light, OverlayTexture.DEFAULT_UV,
					right, slim, false);
			if (player.isPartVisible(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE)) {
				GloveRenderer.drawUpperArm(matrices, vertexConsumers.getBuffer(skin), light, OverlayTexture.DEFAULT_UV,
						right, slim, true);
			}
			GloveRenderer.drawGlove(matrices,
					vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(GloveRenderer.TEXTURE)),
					light, OverlayTexture.DEFAULT_UV, right, slim, 1.0F);
			matrices.pop();
		}
	}

	/** 키프레임 사이를 계산해 pose 에 넣는다. */
	private static void sample(int anim, float progress, float[] pose) {
		if (anim < 0 || anim > GloveAnim.RUSH) {
			return;
		}
		float[][] keys = GloveData.KEYS[anim];
		float t = MathHelper.clamp(progress, 0.0F, 1.0F);
		int i = 0;
		while (i < keys.length - 2 && t >= keys[i + 1][0]) {
			i++;
		}
		float[] a = keys[i];
		float[] b = keys[i + 1];
		float f = MathHelper.clamp((t - a[0]) / Math.max(0.0001F, b[0] - a[0]), 0.0F, 1.0F);
		int easing = (int) a[1];
		if (easing == 1) {
			f = 0.5F - 0.5F * MathHelper.cos(f * MathHelper.PI);
		} else if (easing == 2) {
			f = 1.0F - (1.0F - f) * (1.0F - f) * (1.0F - f);
		} else if (easing == 3) {
			f = f * f * f;
		}
		for (int k = 0; k < 12; k++) {
			pose[k] = MathHelper.lerp(f, a[k + 2], b[k + 2]);
		}
	}
}
