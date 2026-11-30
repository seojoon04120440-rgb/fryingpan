package kr.fryingpan;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;

/**
 * 주방 무기는 공격 게이지가 없다. 언제 때려도 제값이 들어가고,
 * 대신 무기마다 정한 간격(틱)보다 빠른 타격은 무시한다.
 */
public final class AttackPace {
	/** 서버는 통신 지연을 고려해 이만큼 봐준다. */
	private static final int LENIENCY = 2;
	private static final Map<UUID, Integer> LAST = new HashMap<>();

	private AttackPace() {
	}

	/** 이 무기로 다시 때릴 수 있을 때까지의 틱. 주방 근접 무기가 아니면 0 */
	public static int interval(ItemStack stack) {
		if (stack.isOf(FryingPanMod.FRYING_PAN)) {
			return 11;
		}
		if (stack.isOf(FryingPanMod.KITCHEN_TONGS)) {
			return 10;
		}
		if (stack.isOf(FryingPanMod.CULINARY_TORCH) || stack.isOf(FryingPanMod.INDUCTION)) {
			return 8;
		}
		if (stack.isOf(FryingPanMod.MEAT_TENDERIZER)) {
			return 9;
		}
		if (stack.isOf(FryingPanMod.CHINESE_CLEAVER)) {
			return 7;
		}
		if (stack.isOf(FryingPanMod.RUBBER_GLOVES)) {
			return 4;
		}
		if (stack.isOf(FryingPanMod.HAND_MIXER)) {
			return 3;
		}
		return 0;
	}

	static void register() {
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> LAST.clear());
	}

	private static int needed(PlayerEntity player, int interval) {
		return Stuns.isParalyzed(player) ? interval * 3 : Math.max(1, interval - LENIENCY);
	}

	/** 지금(또는 이번 틱에 막) 때릴 수 있는지 */
	static boolean ready(PlayerEntity player) {
		int interval = interval(player.getMainHandStack());
		if (interval == 0 || player.getServer() == null) {
			return true;
		}
		Integer last = LAST.get(player.getUuid());
		int passed = last == null ? Integer.MAX_VALUE : player.getServer().getTicks() - last;
		return passed <= 0 || passed >= needed(player, interval);
	}

	/** 공격 직전. false 면 너무 빨라서 무시한다. */
	public static boolean tryAttack(PlayerEntity player, Entity target) {
		int interval = interval(player.getMainHandStack());
		if (interval == 0 || !(player.getWorld() instanceof ServerWorld world)) {
			return true;
		}
		int now = world.getServer().getTicks();
		Integer last = LAST.get(player.getUuid());
		if (last != null && now >= last && now - last < needed(player, interval)) {
			return false;
		}
		LAST.put(player.getUuid(), now);
		if (target instanceof LivingEntity living) {
			living.timeUntilRegen = 0; // 받아 준 타격은 무적 시간에 씹히지 않는다.
		}
		return true;
	}

	static void reset(PlayerEntity player) {
		LAST.remove(player.getUuid());
	}
}
