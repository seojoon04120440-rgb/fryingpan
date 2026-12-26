package kr.hwando.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import kr.hwando.item.HwandoItem;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	/** 바닐라 방패는 0.25초 뒤부터 막지만 환도는 드는 순간부터 막는다. */
	@Inject(method = "isBlocking", at = @At("HEAD"), cancellable = true)
	private void hwando_art$guardAtOnce(CallbackInfoReturnable<Boolean> cir) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (self.isUsingItem() && HwandoItem.isHwando(self.getActiveItem())) {
			cir.setReturnValue(true);
		}
	}

	/** 막았을 때 나는 나무 방패 소리(상태 29)를 끈다. 쇳소리는 HwandoManager 가 낸다. */
	@Inject(method = "handleStatus", at = @At("HEAD"), cancellable = true)
	private void hwando_art$muteShieldThud(byte status, CallbackInfo ci) {
		if (status == 29 && (Object) this instanceof PlayerEntity player && HwandoItem.isHwando(player.getMainHandStack())
				&& (!player.isUsingItem() || HwandoItem.isHwando(player.getActiveItem()))) {
			ci.cancel();
		}
	}
}
