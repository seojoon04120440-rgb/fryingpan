package kr.fryingpan.mixin;

import kr.fryingpan.GraterSkills;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 치즈 그레이터로 방어하는 동안의 피해 감소와 긁힘 반사 */
@Mixin(LivingEntity.class)
public abstract class GraterDamageMixin {
	@Inject(method = "modifyAppliedDamage", at = @At("RETURN"), cancellable = true)
	private void fryingpan$grater(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
		float before = cir.getReturnValueF();
		float after = GraterSkills.modifyDamage((LivingEntity) (Object) this, source, before);
		if (after != before) {
			cir.setReturnValue(after);
		}
	}
}
