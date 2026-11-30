package kr.fryingpan;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.world.World;

/** 프라이팬으로 때리면 맞은 대상 주변까지 타격한다. */
final class WideSwing {
	private WideSwing() {
	}

	static ActionResult onAttack(PlayerEntity player, World world, Hand hand, Entity hit, EntityHitResult result) {
		if (world instanceof ServerWorld serverWorld
				&& hit instanceof LivingEntity
				&& !player.isSpectator()
				&& player.getMainHandStack().isOf(FryingPanMod.FRYING_PAN)
				&& AttackPace.ready(player)) {
			for (LivingEntity other : Targets.find(serverWorld, player,
					hit.getBoundingBox().expand(PanConfig.SPLASH_RADIUS, 0.5, PanConfig.SPLASH_RADIUS), true)) {
				if (other == hit) {
					continue;
				}
				other.timeUntilRegen = 0;
				if (Strikes.hit(serverWorld, player, player.getMainHandStack(), other,
						PanConfig.SPLASH_DAMAGE)) {
					Strikes.knockback(serverWorld, player, player.getMainHandStack(), other, 0.4,
							other.getX() - player.getX(), other.getZ() - player.getZ());
				}
			}
		}
		return ActionResult.PASS; // 원래 공격은 그대로 진행
	}
}
