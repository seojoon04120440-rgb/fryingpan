package kr.telekinesis.mixin.client;

import kr.telekinesis.client.TelekinesisClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 염력 사용 중 쉬프트 + 휠 → 거리 조절 (핫바가 넘어가지 않게 휠 입력을 가로챔). */
@Mixin(Mouse.class)
public class MouseMixin {
	@Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
	private void telekinesis$onScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
		if (TelekinesisClient.handleScroll(window, vertical)) ci.cancel();
	}
}
