package kr.relic.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import kr.relic.client.anim.AttackInput;
import net.minecraft.client.MinecraftClient;

/** 공격 키를 누른 순간 '???' 공격 모션을 고른다 ({@link AttackInput}) */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
	@Shadow
	protected int attackCooldown;

	@Inject(method = "doAttack", at = @At("HEAD"))
	private void relicblade$attack(CallbackInfoReturnable<Boolean> cir) {
		AttackInput.onAttack((MinecraftClient) (Object) this, this.attackCooldown);
	}
}
