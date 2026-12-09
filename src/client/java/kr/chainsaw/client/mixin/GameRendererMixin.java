package kr.chainsaw.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import kr.chainsaw.client.FormClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;

/** 변신 중 1인칭에서는 바닐라 맨손 대신 관절 몸이 보이므로 바닐라 손은 그리지 않는다. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
	private void chainsawman$hideHand(CallbackInfo ci) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player != null && FormClient.isTransformed(client.player)) {
			ci.cancel();
		}
	}
}
