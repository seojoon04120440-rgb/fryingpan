package kr.fryingpan.client;

import kr.fryingpan.CleaverAnimPayload;
import kr.fryingpan.CleaverConfig;
import kr.fryingpan.CleaverSwingPayload;
import kr.fryingpan.FryingPanMod;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;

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
		ClientPreAttackCallback.EVENT.register(CleaverClient::onAttackKey);
		ClientTickEvents.END_CLIENT_TICK.register(CleaverAnimations::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			CleaverAnimState.clear();
			lastSwing = -1000;
		});
	}

	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		if (clickCount == 0 || player.isSpectator() || player.isUsingItem()
				|| !player.getMainHandStack().isOf(FryingPanMod.CHINESE_CLEAVER)
				|| player.getAttackCooldownProgress(0.5F) < CleaverConfig.CHARGED) {
			return false;
		}
		boolean target = client.crosshairTarget instanceof EntityHitResult hit
				&& hit.getEntity() instanceof LivingEntity living && living.isAlive();
		boolean idle = player.age < lastSwing || player.age - lastSwing > CleaverConfig.COMBO_WINDOW;
		// 허공을 치다가 처음 맞히는 칼질은 1타부터 다시 시작한다.
		step = idle || (target && !hadTarget) ? 0 : (step + 1) % 3;
		lastSwing = player.age;
		hadTarget = target;
		CleaverAnimState.start(player.getId(), step);
		if (ClientPlayNetworking.canSend(CleaverSwingPayload.ID)) {
			ClientPlayNetworking.send(new CleaverSwingPayload(step));
		}
		return false; // 공격 자체는 바닐라가 한다.
	}
}
