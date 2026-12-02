package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.KitchenWeapons;
import kr.fryingpan.RollPayload;
import kr.fryingpan.SpecialAttackPayload;
import kr.fryingpan.SpinPayload;
import kr.fryingpan.TongsAnimPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class FryingPanClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(SpinPayload.ID,
				(payload, context) -> {
					SpinState.start(payload.entityId());
					KitchenMotionClient.skill(payload.entityId(), "pin_spin", 11);
				});

		ClientPlayNetworking.registerGlobalReceiver(TongsAnimPayload.ID,
				(payload, context) -> {
					TongsAnimState.start(payload.entityId(), payload.anim());
					String[] motions = {"tongs_flip", "tongs_slam", "tongs_throw"};
					if (payload.anim() >= 0 && payload.anim() < motions.length) {
						KitchenMotionClient.skill(payload.entityId(), motions[payload.anim()], 10);
					}
				});
		GrabClient.register(); // 잡힌 상태의 입력을 막으므로 다른 좌클릭 처리보다 먼저

		// 밀대를 든 좌클릭은 바닐라 공격·블록 부수기 대신 "굴리기" 요청을 보낸다.
		ClientPreAttackCallback.EVENT.register((client, player, clickCount) -> {
			if (player.isSpectator() || !player.getMainHandStack().isOf(FryingPanMod.ROLLING_PIN)) {
				return false;
			}
			if (clickCount != 0 && !player.isUsingItem() && ClientPlayNetworking.canSend(RollPayload.ID)) {
				ClientPlayNetworking.send(RollPayload.INSTANCE);
			}
			return true;
		});

		// 나머지 주방 무기: 게이지 없이 바로 때리고, 꾹 누르면 이어서 때린다.
		ClientPreAttackCallback.EVENT.register(KitchenAttackClient::onAttackKey);
		ScreenShake.register();
		GloveClient.register();
		InductionClient.register();
		SauceClient.register();
		CleaverClient.register();
		HammerClient.register();
		ToasterClient.register();
		ShearClient.register();
		MicrowaveClient.register();
		GraterClient.register();
		MeatHookClient.register();
		PizzaClient.register();
		KnifeClient.register();
		WokClient.register();
		WheelClient.register();
		IronWokClient.register();
		FridgeClient.register();
		ChainsawClient.register();
		PressureClient.register();
		LadleClient.register();
		EspressoClient.register();
		WaffleClient.register();
		AttachClient.register();
		NoodleClient.register();
		BasketClient.register();
		CarverClient.register();
		SkewerClient.register();
		BreadClient.register();
		PurgatoryClient.register();
		GluttonyClient.register();
		HourglassClient.register();
		HarvestClient.register();
		TwinClient.register();
		RevolveClient.register();
		EclipseClient.register();
		HexDollClient.register();
		KitchenMotionClient.register();
		KitchenTabClient.register();
		SkillHud.register();
		EnchantTooltips.register();
		KitchenTooltips.register();
		MadChefRenderer.register();
		FoodMonsterRenderer.register();
		CustomerRenderer.register();

		// 주방 무기를 들고 있을 때는 손 바꾸기 키(기본 F)를 특수공격이 가져간다.
		// 바닐라가 키 입력을 처리하기 전(틱 시작)에 소비해야 왼손으로 넘어가지 않는다.
		ClientTickEvents.START_CLIENT_TICK.register(client -> {
			if (client.player == null || client.currentScreen != null || client.player.isSpectator()
					|| !KitchenWeapons.isWeapon(client.player.getMainHandStack())) {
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
