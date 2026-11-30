package kr.fryingpan.client;

import kr.fryingpan.CleaverAnim;
import kr.fryingpan.CleaverConfig;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** 1인칭 중식도 모션: 3단 난도질, 발도 자세와 일섬, 만칼 난무 */
public final class CleaverFirstPerson {
	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[] REST = {0, 0, 0, 0, 0, 0};
	private static final float[] DRAWN = {-0.02F, 0.15F, -0.06F, -75, 69, -3};
	private static final float[][][] KEYS = {
			{ // 사선 내려베기
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.16F, 0.14F, 0.30F, 0, 14, -6, -38},
					{0.42F, -0.72F, -0.16F, -0.26F, -48, 24, 52}, {0.62F, -0.80F, -0.26F, -0.20F, -58, 26, 66},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 역사선 올려베기
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.16F, -0.66F, -0.30F, -0.10F, -36, 20, 74},
					{0.42F, 0.02F, 0.30F, -0.28F, -16, -8, -24}, {0.62F, 0.10F, 0.38F, -0.20F, -8, -10, -36},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 수직 내려찍기
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.28F, -0.34F, 0.38F, -0.20F, 36, 0, 6},
					{0.40F, -0.35F, 0.40F, -0.20F, 44, 0, 6}, {0.54F, -0.44F, -0.26F, -0.38F, -84, 6, 8},
					{0.76F, -0.44F, -0.30F, -0.36F, -88, 6, 8}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 일섬
					{0.00F, -0.02F, 0.15F, -0.06F, -75, 69, -3}, {0.20F, -0.54F, 0.34F, -0.12F, -66, 72, -12},
					{0.62F, -0.66F, 0.36F, -0.08F, -66, 76, -16}, {1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 만칼 난무: 치켜들기 → 앞 가리키기 → 다시 치켜들어 내려치기
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.12F, -0.16F, 0.28F, -0.34F, 24, 0, 8},
					{0.21F, -0.16F, 0.30F, -0.34F, 30, 0, 8}, {0.30F, -0.40F, 0.06F, -0.46F, -72, 8, 10},
					{0.50F, -0.40F, 0.08F, -0.44F, -68, 8, 10}, {0.62F, -0.16F, 0.34F, -0.34F, 42, 0, 6},
					{0.71F, -0.44F, -0.34F, -0.36F, -90, 6, 8}, {0.85F, -0.44F, -0.36F, -0.34F, -92, 6, 8},
					{1.00F, 0, 0, 0, 0, 0, 0}}};

	private CleaverFirstPerson() {
	}

	/** 지금 전용 자세를 그려야 하는지 */
	public static boolean isActive(AbstractClientPlayerEntity player) {
		return player.isUsingItem() || CleaverAnimState.get(player.getId()) != null;
	}

	public static void apply(AbstractClientPlayerEntity player, float tickDelta, int side, MatrixStack matrices) {
		float[] pose = REST.clone();
		CleaverAnimState.Play play = CleaverAnimState.get(player.getId());
		if (player.isUsingItem()) { // 허리춤으로 당겨 모으기
			float time = player.getItemUseTime() + tickDelta;
			float pull = MathHelper.clamp(time / CleaverConfig.CHARGE_TICKS, 0.0F, 1.0F);
			pull = 1.0F - (1.0F - pull) * (1.0F - pull);
			for (int i = 0; i < 6; i++) {
				pose[i] = DRAWN[i] * pull;
			}
			if (time >= CleaverConfig.CHARGE_TICKS) { // 다 모이면 칼끝이 떨림
				pose[0] += MathHelper.sin(time * 2.9F) * 0.006F;
				pose[1] += MathHelper.cos(time * 3.7F) * 0.005F;
			}
		} else if (play != null) {
			sample(play.anim(), MathHelper.clamp(play.progress(), 0.0F, 1.0F), pose);
		}
		matrices.translate(side * (0.56F + pose[0]), -0.52F + pose[1], -0.72F + pose[2]);
		// 손잡이를 축으로 회전
		float px = side * 0.0F;
		float py = -0.08F;
		matrices.translate(px, py, 0.0F);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * pose[4]));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * pose[5]));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pose[3]));
		matrices.translate(-px, -py, 0.0F);
	}

	private static void sample(int anim, float t, float[] pose) {
		if (anim < CleaverAnim.SLASH || anim > CleaverAnim.STORM) {
			return;
		}
		float[][] keys = KEYS[anim];
		int i = 0;
		while (i < keys.length - 2 && t >= keys[i + 1][0]) {
			i++;
		}
		float[] a = keys[i];
		float[] b = keys[i + 1];
		float f = MathHelper.clamp((t - a[0]) / Math.max(0.0001F, b[0] - a[0]), 0.0F, 1.0F);
		f = f * f * (3.0F - 2.0F * f);
		for (int k = 0; k < 6; k++) {
			pose[k] = MathHelper.lerp(f, a[k + 1], b[k + 1]);
		}
	}
}
