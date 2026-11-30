package kr.fryingpan.mixin;

import kr.fryingpan.AttackPace;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 주방 무기는 공격 게이지가 늘 가득 차 있다. */
@Mixin(PlayerEntity.class)
public abstract class KitchenGaugeMixin {
	@Inject(method = "getAttackCooldownProgress", at = @At("HEAD"), cancellable = true)
	private void fryingpan$noGauge(float baseTime, CallbackInfoReturnable<Float> cir) {
		if (AttackPace.interval(((PlayerEntity) (Object) this).getMainHandStack()) > 0) {
			cir.setReturnValue(1.0F);
		}
	}
}
