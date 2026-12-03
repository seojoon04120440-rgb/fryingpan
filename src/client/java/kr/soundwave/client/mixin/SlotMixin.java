package kr.soundwave.client.mixin;

import kr.soundwave.client.TabBanners;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 크리에이티브 탭의 배너·빈칸 표시용 칸은 꺼진 칸으로 친다: 그려지지 않고, 마우스가 올라가도 강조·설명이 없고, 집을 수 없다. */
@Mixin(Slot.class)
public abstract class SlotMixin {
	@Inject(method = "isEnabled", at = @At("HEAD"), cancellable = true)
	private void soundwave$hideSectionMarker(CallbackInfoReturnable<Boolean> cir) {
		if (TabBanners.hidden(((Slot) (Object) this).getStack())) {
			cir.setReturnValue(false);
		}
	}
}
