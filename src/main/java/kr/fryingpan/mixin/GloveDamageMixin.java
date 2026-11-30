package kr.fryingpan.mixin;

import kr.fryingpan.GloveGuard;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 고무장갑의 불·전기 절연, 가드 피해 감소, 되던진 투사체의 강화 */
@Mixin(LivingEntity.class)
public abstract class GloveDamageMixin {
	@Inject(method = "modifyAppliedDamage", at = @At("RETURN"), cancellable = true)
	private void fryingpan$gloves(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
		float before = cir.getReturnValueF();
		float after = GloveGuard.modifyDamage((LivingEntity) (Object) this, source, before);
		if (after != before) {
			cir.setReturnValue(after);
		}
	}
}
