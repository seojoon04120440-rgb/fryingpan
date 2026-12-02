package kr.fryingpan.client;

import java.util.HashMap;
import java.util.Map;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.motion.Keyframes;
import kr.fryingpan.HammerAnim;
import kr.fryingpan.HammerAnimPayload;
import kr.fryingpan.HammerConfig;
import kr.fryingpan.HammerSwingPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;

/** 육망치의 클라이언트 쪽: 2연타 입력, 모션 수신, 1인칭 자세 */
public final class HammerClient {
	/** HammerAnim 번호 순서의 1인칭 길이(밀리초) */
	private static final int[] DURATION = {430, 430, 650, 2200};

	// {진행도, x, y, z, 앞뒤 회전, 좌우 회전, 기울기}
	private static final float[] CHARGED = {-0.30F, 0.30F, -0.12F, 42, 0, -6};
	private static final float[][][] KEYS = {
			{ // 내려찍기
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.22F, -0.20F, 0.34F, -0.10F, 40, 0, 4},
					{0.46F, -0.44F, -0.16F, -0.34F, -80, 6, 8}, {0.66F, -0.44F, -0.20F, -0.32F, -85, 6, 8},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 올려치기
					{0.00F, 0, 0, 0, 0, 0, 0}, {0.20F, -0.30F, -0.30F, -0.18F, -72, 10, 34},
					{0.46F, -0.40F, 0.20F, -0.36F, -4, 0, -8}, {0.64F, -0.28F, 0.38F, -0.24F, 34, -6, -22},
					{1.00F, 0, 0, 0, 0, 0, 0}},
			{ // 지진 스매시
					{0.00F, -0.30F, 0.30F, -0.12F, 42, 0, -6}, {0.22F, -0.52F, -0.30F, -0.42F, -92, 4, 6},
					{0.70F, -0.52F, -0.33F, -0.40F, -95, 4, 6}, {1.00F, 0, 0, 0, 0, 0, 0}}};

	private record Play(int anim, long start) {
		float progress() {
			return (Util.getMeasuringTimeMs() - this.start) / (float) DURATION[this.anim];
		}
	}

	private static final Map<Integer, Play> PLAYS = new HashMap<>();
	private static int step;
	private static int lastSwing = -1000;
	private static boolean hadTarget;

	private HammerClient() {
	}

	static void register() {
		HammerAnimations.register();
		ClientPlayNetworking.registerGlobalReceiver(HammerAnimPayload.ID,
				(payload, context) -> start(payload.entityId(), payload.anim()));
		ClientTickEvents.END_CLIENT_TICK.register(HammerAnimations::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PLAYS.clear();
			lastSwing = -1000;
		});
	}

	private static void start(int entityId, int anim) {
		if (anim >= HammerAnim.SMASH && anim <= HammerAnim.RUSH) {
			PLAYS.put(entityId, new Play(anim, Util.getMeasuringTimeMs()));
			HammerAnimations.play(entityId, anim);
		}
	}

	private static Play get(int entityId) {
		Play play = PLAYS.get(entityId);
		if (play != null && play.progress() >= 1.0F) {
			PLAYS.remove(entityId);
			return null;
		}
		return play;
	}

	/** 러시 중(마지막 일격까지)에는 평타를 내지 않는다. */
	static boolean isRushing(int entityId) {
		Play play = get(entityId);
		return play != null && play.anim() == HammerAnim.RUSH && play.progress() < 0.86F;
	}

	/** 내려찍기 → 올려치기 순서로 내고 서버에 알린다. */
	static void swing(ClientPlayerEntity player, boolean target) {
		boolean idle = player.age < lastSwing || player.age - lastSwing > HammerConfig.COMBO_WINDOW;
		// 허공을 치다가 처음 맞히는 망치질은 1타부터 다시 시작한다.
		step = idle || (target && !hadTarget) ? 0 : (step + 1) % 2;
		lastSwing = player.age;
		hadTarget = target;
		start(player.getId(), step);
		if (ClientPlayNetworking.canSend(HammerSwingPayload.ID)) {
			ClientPlayNetworking.send(new HammerSwingPayload(step));
		}
	}

	public static boolean isPosing(PlayerEntity player) {
		return HammerAnimations.isPosing(player);
	}

	/** 보조 손의 음식을 먹는 것은 모으기가 아니다. */
	private static boolean charging(AbstractClientPlayerEntity player) {
		return player.isUsingItem() && player.getActiveItem().isOf(FryingPanMod.MEAT_TENDERIZER);
	}

	/** 지금 1인칭 동작. 평소 자세면 null */
	static Object motionKey(AbstractClientPlayerEntity player) {
		return charging(player) ? "charge" : get(player.getId());
	}

	static float[] firstPerson(AbstractClientPlayerEntity player, float tickDelta) {
		float[] pose = new float[6];
		Play play = get(player.getId());
		if (charging(player)) { // 머리 위로 치켜들기
			float time = player.getItemUseTime() + tickDelta;
			float pull = MathHelper.clamp(time / HammerConfig.CHARGE_TICKS, 0.0F, 1.0F);
			pull = 1.0F - (1.0F - pull) * (1.0F - pull);
			for (int i = 0; i < 6; i++) {
				pose[i] = CHARGED[i] * pull;
			}
			if (time >= HammerConfig.CHARGE_TICKS) { // 다 모이면 힘이 넘쳐 떨림
				pose[0] += MathHelper.sin(time * 2.9F) * 0.008F;
				pose[1] += MathHelper.cos(time * 3.7F) * 0.007F;
			}
		} else if (play != null) {
			float t = MathHelper.clamp(play.progress(), 0.0F, 1.0F);
			if (play.anim() == HammerAnim.RUSH) {
				rush(t * DURATION[HammerAnim.RUSH], pose);
			} else {
				Keyframes.sample(KEYS[play.anim()], t, pose);
			}
		}
		return pose;
	}

	/** 100톤 다짐 러시: 서버 타격(0.3초부터 0.1초마다)에 맞춰 좌우로 난타하고, 1.8초에 내려찍는다. */
	private static void rush(float ms, float[] pose) {
		float[][] finish = {
				{1400, -0.42F, -0.14F, -0.34F, -82, 0, 0}, {1700, -0.34F, 0.42F, -0.10F, 52, 0, 0},
				{1800, -0.52F, -0.32F, -0.44F, -94, 4, 6}, {2000, -0.52F, -0.34F, -0.42F, -96, 4, 6},
				{2200, 0, 0, 0, 0, 0, 0}};
		if (ms >= 1400) {
			Keyframes.sample(finish, ms, pose);
			return;
		}
		float weight = MathHelper.clamp(ms / 250.0F, 0.0F, 1.0F);
		float beat = (ms - 300.0F) / 100.0F; // 정수일 때 타격
		float up = Math.abs(MathHelper.sin(beat * MathHelper.PI)); // 타격 사이에는 들어올림
		float lane = MathHelper.cos(beat * MathHelper.PI * 0.5F);
		pose[0] = (-0.42F + 0.26F * lane) * weight;
		pose[1] = (-0.14F + 0.34F * up) * weight;
		pose[2] = (-0.34F + 0.14F * up) * weight;
		pose[3] = (-82.0F + 70.0F * up) * weight;
		pose[4] = 8.0F * lane * weight;
		pose[5] = 24.0F * lane * weight;
	}
}
