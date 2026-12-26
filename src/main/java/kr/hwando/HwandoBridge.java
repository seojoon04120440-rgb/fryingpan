package kr.hwando;

import kr.hwando.combat.HwandoManager;
import net.minecraft.entity.player.PlayerEntity;

/** 공통 코드(아이템, 이벤트)가 클라이언트 상태를 물어보는 창구. 전용 서버에서는 client 가 끝까지 null 이다. */
public final class HwandoBridge {
	private static Client client;

	public interface Client {
		boolean isExhausted(PlayerEntity player);

		/** 우클릭으로 방어를 시작한 순간. */
		void onGuardStart(PlayerEntity player);
	}

	private HwandoBridge() {
	}

	public static void setClient(Client value) {
		client = value;
	}

	public static boolean isExhausted(PlayerEntity player) {
		if (player.getWorld().isClient) {
			return client != null && client.isExhausted(player);
		}
		return HwandoManager.get(player).exhausted();
	}

	public static void clientGuardStart(PlayerEntity player) {
		if (client != null) {
			client.onGuardStart(player);
		}
	}
}
