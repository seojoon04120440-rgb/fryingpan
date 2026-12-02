package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.CleaverAnim;
import kr.fryingpan.CleaverConfig;
import kr.fryingpan.motion.Keyframes;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.MathHelper;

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

	/** 보조 손의 음식을 먹는 것은 모으기가 아니다. */
	private static boolean charging(AbstractClientPlayerEntity player) {
		return player.isUsingItem() && player.getActiveItem().isOf(FryingPanMod.CHINESE_CLEAVER);
	}

	/** 지금 1인칭 동작. 평소 자세면 null */
	static Object motionKey(AbstractClientPlayerEntity player) {
		return charging(player) ? "charge" : CleaverAnimState.get(player.getId());
	}

	static float[] firstPerson(AbstractClientPlayerEntity player, float tickDelta) {
		float[] pose = REST.clone();
		CleaverAnimState.Play play = CleaverAnimState.get(player.getId());
		if (charging(player)) { // 허리춤으로 당겨 모으기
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
		} else if (play != null && play.anim() >= CleaverAnim.SLASH && play.anim() <= CleaverAnim.STORM) {
			Keyframes.sample(KEYS[play.anim()], MathHelper.clamp(play.progress(), 0.0F, 1.0F), pose);
		}
		return pose;
	}
}
