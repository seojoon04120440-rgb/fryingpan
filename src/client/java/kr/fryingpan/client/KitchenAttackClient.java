package kr.fryingpan.client;

import kr.fryingpan.AttackPace;
import kr.fryingpan.FryingPanMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Tameable;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;

/** 게이지 없이 클릭하는 대로 때리고, 좌클릭을 누르고 있으면 조준한 대상을 계속 때린다. */
final class KitchenAttackClient {
	private static int lastSwing = -1000;

	private KitchenAttackClient() {
	}

	static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		ItemStack stack = player.getMainHandStack();
		int interval = AttackPace.interval(stack);
		if (interval == 0 || player.isSpectator()) {
			return false;
		}
		if (stack.isOf(FryingPanMod.RUBBER_GLOVES) && GloveAnimState.isRushing(player.getId())) {
			return true;
		}
		if (stack.isOf(FryingPanMod.MEAT_TENDERIZER) && HammerClient.isRushing(player.getId())) {
			return true;
		}
		if (player.isUsingItem()) {
			return false;
		}
		if (stack.isOf(FryingPanMod.HAND_MIXER)) { // 터보 중에는 공격속도가 올라 간격이 짧아진다.
			interval = Math.min(interval, MathHelper.ceil(player.getAttackCooldownProgressPerTick()));
		}
		LivingEntity target = client.crosshairTarget instanceof EntityHitResult hit
				&& hit.getEntity() instanceof LivingEntity living && living.isAlive() ? living : null;
		boolean ready = player.age < lastSwing || player.age - lastSwing >= interval;
		if (clickCount != 0) {
			if (client.crosshairTarget != null && client.crosshairTarget.getType() == HitResult.Type.BLOCK) {
				return false; // 블록 캐기는 그대로 둔다.
			}
			if (!ready) {
				return true;
			}
			swing(player, stack, target != null);
			return false; // 공격 자체는 바닐라가 한다.
		}
		// 꾹 누르기: 내 펫은 자동으로 때리지 않는다.
		if (client.interactionManager == null || target == null
				|| (target instanceof Tameable pet && player.getUuid().equals(pet.getOwnerUuid()))) {
			return false;
		}
		if (ready) {
			swing(player, stack, true);
			client.interactionManager.attackEntity(player, target);
			player.swingHand(Hand.MAIN_HAND);
		}
		return true;
	}

	private static void swing(ClientPlayerEntity player, ItemStack stack, boolean target) {
		lastSwing = player.age;
		if (stack.isOf(FryingPanMod.RUBBER_GLOVES)) {
			GloveClient.punch(player, target);
		} else if (stack.isOf(FryingPanMod.CHINESE_CLEAVER)) {
			CleaverClient.swing(player, target);
		} else if (stack.isOf(FryingPanMod.INDUCTION)) {
			InductionClient.swing(player);
		} else if (stack.isOf(FryingPanMod.MEAT_TENDERIZER)) {
			HammerClient.swing(player, target);
		}
	}
}
