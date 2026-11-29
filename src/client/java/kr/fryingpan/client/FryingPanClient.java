package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.SpecialAttackPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class FryingPanClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// 프라이팬을 들고 있을 때는 손 바꾸기 키(기본 F)를 특수공격이 가져간다.
		// 바닐라가 키 입력을 처리하기 전(틱 시작)에 소비해야 왼손으로 넘어가지 않는다.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || client.currentScreen != null || client.player.isSpectator()
					|| !client.player.getMainHandStack().isOf(FryingPanMod.FRYING_PAN)) {
				return;
			}
			boolean pressed = false;
			while (client.options.swapHandsKey.wasPressed()) {
				pressed = true;
			}
			if (pressed && ClientPlayNetworking.canSend(SpecialAttackPayload.ID)) {
				ClientPlayNetworking.send(SpecialAttackPayload.INSTANCE);
			}
		});
	}
}
