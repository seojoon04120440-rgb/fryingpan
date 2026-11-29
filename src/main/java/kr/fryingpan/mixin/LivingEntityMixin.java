package kr.fryingpan.mixin;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.PanConfig;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 프라이팬과 밀대는 조금 더 느리고 묵직하게 휘두른다. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@Inject(method = "getHandSwingDuration", at = @At("RETURN"), cancellable = true)
	private void fryingpan$heavySwing(CallbackInfoReturnable<Integer> cir) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (self.getMainHandStack().isOf(FryingPanMod.FRYING_PAN)
				|| self.getMainHandStack().isOf(FryingPanMod.ROLLING_PIN)) {
			cir.setReturnValue(cir.getReturnValueI() + PanConfig.EXTRA_SWING_TICKS);
		}
	}
}
