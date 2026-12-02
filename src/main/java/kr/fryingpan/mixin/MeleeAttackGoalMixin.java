package kr.fryingpan.mixin;

import kr.fryingpan.FridgeChill;
import kr.fryingpan.FridgeConfig;
import kr.fryingpan.HexCurse;
import kr.fryingpan.HexDollConfig;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.mob.PathAwareEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 냉기가 쌓였거나 목에 저주 압정이 꽂힌 몹은 다음 근접 공격이 늦어진다. (몹은 공격 속도 능력치를 쓰지 않는다) */
@Mixin(MeleeAttackGoal.class)
public abstract class MeleeAttackGoalMixin {
	@Shadow
	@Final
	protected PathAwareEntity mob;

	@Shadow
	private int cooldown;

	@Inject(method = "resetCooldown", at = @At("TAIL"))
	private void fryingpan$chill(CallbackInfo ci) {
		double delay = FridgeConfig.CHILL_ATTACK_DELAY * FridgeChill.stacks(mob)
				+ (HexCurse.isChoked(mob) ? HexDollConfig.THROAT_MELEE_DELAY : 0.0);
		if (delay > 0.0) {
			cooldown += (int) Math.round(cooldown * delay);
		}
	}
}
