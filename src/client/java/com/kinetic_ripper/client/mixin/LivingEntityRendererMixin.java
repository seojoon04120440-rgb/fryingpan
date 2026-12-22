package com.kinetic_ripper.client.mixin;

import com.kinetic_ripper.client.render.RipperPose;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 피니셔에서 몸 전체를 한 바퀴 돌린다. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	@Inject(method = "setupTransforms(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/util/math/MatrixStack;FFF)V", at = @At("HEAD"))
	private void kineticRipper$spin(LivingEntity entity, MatrixStack matrices, float animationProgress, float bodyYaw, float tickDelta, CallbackInfo ci) {
		if (entity instanceof PlayerEntity player) {
			float spin = RipperPose.bodySpin(player);
			if (spin != 0f) {
				matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spin));
			}
		}
	}
}
