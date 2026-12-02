package kr.fryingpan.mixin;

import kr.fryingpan.Attachments;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 부착물의 피해 효과 (계란후라이, 소금, 고추, 허브, 마늘) */
@Mixin(LivingEntity.class)
public abstract class AttachmentDamageMixin {
	@ModifyVariable(method = "modifyAppliedDamage", at = @At("HEAD"), argsOnly = true)
	private float fryingpan$attachments(float amount, DamageSource source) {
		return Attachments.modifyDamage((LivingEntity) (Object) this, source, amount);
	}
}
