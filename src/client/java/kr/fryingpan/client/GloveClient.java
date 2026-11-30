package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.GloveAnimPayload;
import kr.fryingpan.GloveConfig;
import kr.fryingpan.GlovePunchPayload;
import kr.fryingpan.RubberGlovesItem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Tameable;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;

/** 고무장갑의 클라이언트 쪽: 렌더링 등록, 콤보 입력, 꾹 눌러 연타 */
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
		ClientPreAttackCallback.EVENT.register(GloveClient::onAttackKey);
		ClientTickEvents.END_CLIENT_TICK.register(GloveAnimations::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			GloveAnimState.clear();
			lastPunch = -1000;
		});
		// 난타 중에는 가드가 안 올라간다. (서버도 같은 규칙)
		RubberGlovesItem.clientBusy = player -> GloveAnimState.isRushing(player.getId());
	}

	private static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		if (player.isSpectator() || !player.getMainHandStack().isOf(FryingPanMod.RUBBER_GLOVES)) {
			return false;
		}
		if (GloveAnimState.isRushing(player.getId())) {
			return true;
		}
		if (player.isUsingItem()) {
			return false;
		}
		LivingEntity target = client.crosshairTarget instanceof EntityHitResult hit
				&& hit.getEntity() instanceof LivingEntity living && living.isAlive() ? living : null;
		if (clickCount != 0) {
			if (player.getAttackCooldownProgress(0.5F) >= GloveConfig.CHARGED) {
				punch(player, target != null);
			}
			return false; // 공격 자체는 바닐라가 한다.
		}
		// 꾹 누르고 있으면 공격 게이지가 찰 때마다 이어서 때린다. (내 펫은 제외)
		if (client.interactionManager == null || target == null
				|| (target instanceof Tameable pet && player.getUuid().equals(pet.getOwnerUuid()))) {
			return false; // 블록 캐기 같은 것은 그대로 둔다.
		}
		if (player.getAttackCooldownProgress(0.5F) >= 1.0F) {
			punch(player, true);
			client.interactionManager.attackEntity(player, target);
			player.swingHand(Hand.MAIN_HAND);
		}
		return true;
	}

	/** 잽 → 스트레이트 → 훅 순서로 내고, 서버에 몇 번째 주먹인지 알린다. */
	private static void punch(ClientPlayerEntity player, boolean target) {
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
