package kr.fryingpan.mixin;

import kr.fryingpan.HammerConfig;
import kr.fryingpan.HexCurse;
import kr.fryingpan.Tenderize;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 연육되었거나 심장에 저주 압정이 꽂힌 대상은 모든 피해를 더 크게 받는다. */
@Mixin(LivingEntity.class)
public abstract class TenderizedDamageMixin {
	@Inject(method = "modifyAppliedDamage", at = @At("RETURN"), cancellable = true)
	private void fryingpan$tender(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (!self.getWorld().isClient) {
			int stacks = Tenderize.stacks(self);
			// 연육과 심장 압정은 함께 곱한다.
			float factor = (1.0F + HammerConfig.DAMAGE_PER_STACK * stacks) * HexCurse.amplify(self);
			if (factor != 1.0F) {
				cir.setReturnValue(cir.getReturnValueF() * factor);
			}
		}
	}
}
