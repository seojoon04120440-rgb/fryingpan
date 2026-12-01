package kr.fryingpan.mixin;

import kr.fryingpan.GraterSkills;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 치즈 그레이터로 방어하는 동안의 피해 감소와 긁힘 반사.
 * 반환값이 아니라 들어오는 값을 줄여서, 같은 곳을 고치는 다른 처리(연육 등)와 함께 적용되게 한다.
 */
@Mixin(LivingEntity.class)
public abstract class GraterDamageMixin {
	@ModifyVariable(method = "modifyAppliedDamage", at = @At("HEAD"), argsOnly = true)
	private float fryingpan$grater(float amount, DamageSource source) {
		return GraterSkills.modifyDamage((LivingEntity) (Object) this, source, amount);
	}
}
