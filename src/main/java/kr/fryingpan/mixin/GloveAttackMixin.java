package kr.fryingpan.mixin;

import kr.fryingpan.AttackPace;
import kr.fryingpan.CleaverSkills;
import kr.fryingpan.GloveCombo;
import kr.fryingpan.HammerSkills;
import kr.fryingpan.InductionSkills;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 공격 직전: 너무 빠른 타격은 막고, 콤보 판정을 준비한다. */
@Mixin(PlayerEntity.class)
public abstract class GloveAttackMixin {
	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void fryingpan$beforeAttack(Entity target, CallbackInfo ci) {
		PlayerEntity player = (PlayerEntity) (Object) this;
		if (!AttackPace.tryAttack(player, target)) {
			ci.cancel();
			return;
		}
		GloveCombo.beforeAttack(player);
		CleaverSkills.beforeAttack(player, target);
		InductionSkills.beforeAttack(player);
		HammerSkills.beforeAttack(player, target);
	}
}
