package kr.gravityvector.mixin.client;

import kr.gravityvector.client.ClientGravity;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 시야 행렬에 카메라 롤을 넣는다: 뷰 = Rz(roll)·Rx(pitch)·Ry(yaw+180). 피치 회전 직전에 곱한다. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Inject(method = "renderWorld", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/render/Camera;getPitch()F", ordinal = 0))
	private void gravityvector$roll(float tickDelta, long limitTime, MatrixStack matrices, CallbackInfo ci) {
		float r = ClientGravity.roll;
		if (r != 0f) matrices.multiply(RotationAxis.POSITIVE_Z.rotation(r));
	}
}
