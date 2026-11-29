package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.Tameable;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.MathHelper;

/** 핸드믹서를 들고 좌클릭을 누르고 있으면, 조준한 대상을 공격속도에 맞춰 계속 때린다. */
final class MixerAutoAttack {
	private static int lastAttack;

	private MixerAutoAttack() {
	}

	static boolean onAttackKey(MinecraftClient client, ClientPlayerEntity player, int clickCount) {
		if (!player.getMainHandStack().isOf(FryingPanMod.HAND_MIXER)) {
			return false;
		}
		if (clickCount != 0) {
			lastAttack = player.age; // 새로 누른 클릭은 바닐라가 처리한다.
			return false;
		}
		if (player.isSpectator() || player.isUsingItem() || client.interactionManager == null
				|| !(client.crosshairTarget instanceof EntityHitResult hit)
				|| !(hit.getEntity() instanceof LivingEntity target) || !target.isAlive()
				// 꾹 누르다가 내 펫이 지나가도 자동으로 때리지는 않는다.
				|| (target instanceof Tameable pet && player.getUuid().equals(pet.getOwnerUuid()))) {
			return false; // 블록 캐기 같은 것은 그대로 둔다.
		}
		// 터보 중에는 공격속도가 올라서 간격도 저절로 짧아진다.
		int interval = MathHelper.ceil(player.getAttackCooldownProgressPerTick());
		if (Math.abs(player.age - lastAttack) >= interval) {
			client.interactionManager.attackEntity(player, target);
			player.swingHand(Hand.MAIN_HAND);
			lastAttack = player.age;
		}
		return true;
	}
}
