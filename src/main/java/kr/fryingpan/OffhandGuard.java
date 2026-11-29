package kr.fryingpan;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;

/** 인벤토리 등 어떤 방법으로든 왼손에 들어간 프라이팬은 인벤토리로 돌려보낸다. */
final class OffhandGuard {
	private OffhandGuard() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
				ItemStack offhand = player.getOffHandStack();
				if (player.isAlive() && offhand.isOf(FryingPanMod.FRYING_PAN)) {
					ItemStack moved = offhand.copy();
					player.setStackInHand(Hand.OFF_HAND, ItemStack.EMPTY);
					// 빈칸이 없으면 발밑에 떨어뜨린다. (사라지지 않음)
					player.getInventory().offerOrDrop(moved);
				}
			}
		});
	}
}
