package kr.fryingpan;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/** 하늘의 실제 태양을 개기일식 태양(칠흑 원반 + 백은·황금 코로나)으로 바꾸라고 같은 월드의 모든 플레이어에게 알린다. */
final class EclipseSky {
	private EclipseSky() {
	}

	static void broadcast(ServerWorld world, int ticks, int scale) {
		EclipseSkyPayload payload = new EclipseSkyPayload(Math.max(0, ticks), scale);
		for (ServerPlayerEntity player : world.getPlayers()) {
			if (player.networkHandler != null && ServerPlayNetworking.canSend(player, payload.getId())) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}
}
