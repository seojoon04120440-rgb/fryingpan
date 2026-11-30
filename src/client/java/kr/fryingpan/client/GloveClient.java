package kr.fryingpan.client;

import kr.fryingpan.GloveAnimPayload;
import kr.fryingpan.GloveConfig;
import kr.fryingpan.GlovePunchPayload;
import kr.fryingpan.RubberGlovesItem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;

/** 고무장갑의 클라이언트 쪽: 렌더링 등록과 콤보 순서 */
final class GloveClient {
	private static int step;
	private static int lastPunch = -1000;
	private static boolean hadTarget;

	private GloveClient() {
	}

	static void register() {
		GloveAnimations.register();
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerEntityRenderer playerRenderer) {
				helper.register(new GloveFeatureRenderer(playerRenderer));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(GloveAnimPayload.ID,
				(payload, context) -> GloveAnimState.start(payload.entityId(), payload.anim()));
		ClientTickEvents.END_CLIENT_TICK.register(GloveAnimations::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			GloveAnimState.clear();
			lastPunch = -1000;
		});
		// 난타 중에는 가드가 안 올라간다. (서버도 같은 규칙)
		RubberGlovesItem.clientBusy = player -> GloveAnimState.isRushing(player.getId());
	}

	/** 잽 → 스트레이트 → 훅 순서로 내고, 서버에 몇 번째 주먹인지 알린다. */
	static void punch(ClientPlayerEntity player, boolean target) {
		boolean idle = player.age < lastPunch || player.age - lastPunch > GloveConfig.COMBO_WINDOW;
		// 허공을 치다가 처음 맞히는 주먹은 잽부터 다시 시작한다.
		step = idle || (target && !hadTarget) ? 0 : (step + 1) % 3;
		lastPunch = player.age;
		hadTarget = target;
		GloveAnimState.start(player.getId(), step);
		if (ClientPlayNetworking.canSend(GlovePunchPayload.ID)) {
			ClientPlayNetworking.send(new GlovePunchPayload(step));
		}
	}
}
