package kr.fryingpan;

import java.util.List;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;

/** 프라이팬·밀대·토치·핸드믹서·집게의 3인칭 모션 이름과, 서버가 알려 줘야 하는 특수 동작 */
public final class KitchenMotion {
	public static final int PAN_RISE = 0;
	public static final int PAN_CRASH = 1;
	public static final int PIN_PRESS = 2;
	public static final int TORCH_THROW = 3;
	public static final int MIXER_TURBO = 4;
	public static final int TONGS_GRAB = 5;
	/** 위 번호 순서의 애니메이션 파일 이름 */
	public static final List<String> SKILLS = List.of("pan_rise", "pan_crash", "pin_press",
			"torch_throw", "mixer_turbo", "tongs_grab");
	/** 모든 애니메이션 파일 이름 */
	public static final List<String> ALL = List.of("pan_slam", "pan_rise", "pan_crash", "pan_guard", "pin_roll",
			"pin_spin", "pin_press", "torch_poke", "torch_flame", "torch_throw", "mixer_whisk", "mixer_vortex",
			"mixer_turbo", "tongs_jab", "tongs_flip", "tongs_slam", "tongs_throw", "tongs_grab", "tongs_hold");

	private KitchenMotion() {
	}

	/** 본인과 주변 플레이어 화면에서 특수 동작을 재생한다. */
	static void send(PlayerEntity player, int motion) {
		if (!(player instanceof ServerPlayerEntity self) || self.networkHandler == null) {
			return;
		}
		KitchenMotionPayload payload = new KitchenMotionPayload(player.getId(), motion);
		for (ServerPlayerEntity other : PlayerLookup.tracking(self)) {
			if (other != self && ServerPlayNetworking.canSend(other, KitchenMotionPayload.ID)) {
				ServerPlayNetworking.send(other, payload);
			}
		}
		if (ServerPlayNetworking.canSend(self, KitchenMotionPayload.ID)) {
			ServerPlayNetworking.send(self, payload);
		}
	}
}
