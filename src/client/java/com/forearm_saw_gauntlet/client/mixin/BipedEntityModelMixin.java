package com.forearm_saw_gauntlet.client.mixin;

import com.forearm_saw_gauntlet.client.render.BodyPose;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3인칭 팔·몸통 동작. 바닐라 자세가 정해진 뒤에 덧입힌다. */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin {
	@Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void forearmSaw$pose(LivingEntity entity, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof PlayerEntity player) {
			BodyPose.apply((BipedEntityModel<?>) (Object) this, player);
		}
	}
}
