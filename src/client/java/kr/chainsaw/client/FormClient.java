package kr.chainsaw.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import kr.chainsaw.CsmNet;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.HitResult;

/** 클라이언트 쪽 변신 상태: 누가 변신했는지, 내 피 게이지, 키 입력, 공격 동작 */
public final class FormClient {
	public static final Set<UUID> TRANSFORMED = new HashSet<>();
	@Nullable
	public static CsmNet.FormStatePayload state;
	@Nullable
	static FormRenderer renderer;

	private static final Map<Integer, Boolean> SWINGING = new HashMap<>();
	private static final Map<Integer, Integer> SWING_COUNT = new HashMap<>();
	private static boolean wasUsing;

	private FormClient() {
	}

	public static boolean isTransformed(Entity entity) {
		return entity instanceof AbstractClientPlayerEntity && TRANSFORMED.contains(entity.getUuid());
	}

	/** 이 엔티티를 변신한 모습으로 그려야 하면 그 렌더러. 1인칭의 내 몸(손)은 원래대로 둔다. */
	@Nullable
	public static EntityRenderer<?, ?> rendererFor(Entity entity) {
		if (renderer == null || !isTransformed(entity)) {
			return null;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		if (entity == client.player && client.options.getPerspective().isFirstPerson()) {
			return null;
		}
		return renderer;
	}

	static void tick(MinecraftClient client) {
		if (client.player == null || client.world == null) {
			return;
		}
		while (ChainsawClient.CORD_KEY.wasPressed()) {
			if (!CutsceneClient.isActive() && ClientPlayNetworking.canSend(CsmNet.TransformPayload.ID)) {
				ClientPlayNetworking.send(CsmNet.TransformPayload.INSTANCE);
			}
		}
		// 변신 중 빈손 우클릭(허공): 회전 베기
		boolean using = client.options.useKey.isPressed();
		if (using && !wasUsing && client.currentScreen == null && isTransformed(client.player)
				&& client.player.getMainHandStack().isEmpty()
				&& (client.crosshairTarget == null || client.crosshairTarget.getType() == HitResult.Type.MISS)
				&& ClientPlayNetworking.canSend(CsmNet.SpinPayload.ID)) {
			ClientPlayNetworking.send(CsmNet.SpinPayload.INSTANCE);
		}
		wasUsing = using;
		// 변신한 플레이어가 팔을 휘두르기 시작하면 좌우 번갈아 베는 동작
		for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
			if (!isTransformed(player)) {
				continue;
			}
			boolean swinging = player.handSwinging;
			boolean before = SWINGING.getOrDefault(player.getId(), false);
			if (swinging && (!before || player.handSwingTicks == 0)) {
				int count = SWING_COUNT.merge(player.getId(), 1, Integer::sum);
				FormAnimatable.INSTANCE.triggerAnim(player, "action", count % 2 == 0 ? "attack_left" : "attack_right");
			}
			SWINGING.put(player.getId(), swinging);
		}
	}
}
