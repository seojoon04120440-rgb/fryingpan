package kr.gravityvector.mixin.client;

import kr.gravityvector.client.ClientGravity;
import kr.gravityvector.gravity.GravityMath;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 중력이 바뀐 플레이어 모델을 발바닥 면 기준으로 눕힌다/뒤집는다 (보간 포함). */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@Inject(method = "setupTransforms", at = @At("HEAD"))
	private void gravityvector$rotateModel(LivingEntity entity, MatrixStack matrices, float animationProgress,
										   float bodyYaw, float tickDelta, CallbackInfo ci) {
		if (!(entity instanceof PlayerEntity p)) return;
		float now = ClientGravity.now(tickDelta);
		if (!ClientGravity.isActive(p, now)) return;
		Quaternionf q = ClientGravity.modelFrame(p, now);
		Vec3d down = GravityMath.rotate(q, new Vec3d(0, -1, 0));
		Vec3d feet = GravityMath.feetOffset(p, down);
		matrices.translate(feet.x, feet.y, feet.z);
		matrices.multiply(q);
	}
}
