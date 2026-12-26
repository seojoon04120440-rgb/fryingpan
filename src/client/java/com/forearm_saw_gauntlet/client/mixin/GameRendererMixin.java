package com.forearm_saw_gauntlet.client.mixin;

import com.forearm_saw_gauntlet.client.fx.CameraFx;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 카메라 킥과 시야각 펀치. 조준 방향은 바꾸지 않는다. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "tiltViewWhenHurt(Lnet/minecraft/client/util/math/MatrixStack;F)V", at = @At("HEAD"))
	private void forearmSaw$kick(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
		CameraFx.tilt(matrices, tickDelta);
	}

	@Inject(method = "getFov(Lnet/minecraft/client/render/Camera;FZ)D", at = @At("RETURN"), cancellable = true)
	private void forearmSaw$fov(Camera camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Double> cir) {
		float scale = CameraFx.fov(tickDelta);
		// 손을 그릴 때의 시야각은 그대로 둔다
		if (changingFov && scale != 1f) {
			cir.setReturnValue(cir.getReturnValueD() * scale);
		}
	}
}
