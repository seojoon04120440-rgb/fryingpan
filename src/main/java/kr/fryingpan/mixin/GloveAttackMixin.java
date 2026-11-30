package kr.fryingpan.mixin;

import kr.fryingpan.CleaverSkills;
import kr.fryingpan.GloveCombo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 콤보 판정을 위해 공격 직전의 공격 게이지를 읽는다. */
@Mixin(PlayerEntity.class)
public abstract class GloveAttackMixin {
	@Inject(method = "attack", at = @At("HEAD"))
	private void fryingpan$charge(Entity target, CallbackInfo ci) {
		GloveCombo.beforeAttack((PlayerEntity) (Object) this);
		CleaverSkills.beforeAttack((PlayerEntity) (Object) this, target);
	}
}
