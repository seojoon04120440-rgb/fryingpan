package kr.fryingpan.client;

import kr.fryingpan.CleaverAnimPayload;
import kr.fryingpan.CleaverConfig;
import kr.fryingpan.CleaverSwingPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.network.ClientPlayerEntity;

/** 중식도의 클라이언트 쪽: 모션 수신과 3단 콤보 입력 */
final class CleaverClient {
	private static int step;
	private static int lastSwing = -1000;
	private static boolean hadTarget;

	private CleaverClient() {
	}

	static void register() {
		CleaverAnimations.register();
		ClientPlayNetworking.registerGlobalReceiver(CleaverAnimPayload.ID,
				(payload, context) -> CleaverAnimState.start(payload.entityId(), payload.anim()));
		ClientTickEvents.END_CLIENT_TICK.register(CleaverAnimations::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			CleaverAnimState.clear();
			lastSwing = -1000;
		});
	}

	/** 칼을 휘두르는 순간: 1타 → 2타 → 3타 순서로 내고 서버에 알린다. */
	static void swing(ClientPlayerEntity player, boolean target) {
		boolean idle = player.age < lastSwing || player.age - lastSwing > CleaverConfig.COMBO_WINDOW;
		// 허공을 치다가 처음 맞히는 칼질은 1타부터 다시 시작한다.
		step = idle || (target && !hadTarget) ? 0 : (step + 1) % 3;
		lastSwing = player.age;
		hadTarget = target;
		CleaverAnimState.start(player.getId(), step);
		if (ClientPlayNetworking.canSend(CleaverSwingPayload.ID)) {
			ClientPlayNetworking.send(new CleaverSwingPayload(step));
		}
	}
}
