package kr.fryingpan.client.mixin;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.KitchenWeapons;
import kr.fryingpan.client.FryingPanAnimation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3인칭(다른 플레이어에게 보이는 모습): 머리 위로 들었다가 내려찍는 팔 동작. */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin {
	@Shadow
	@Final
	public ModelPart rightArm;

	@Shadow
	@Final
	public ModelPart leftArm;

	@Inject(method = "animateArms", at = @At("HEAD"), cancellable = true)
	private void fryingpan$slam(BipedEntityRenderState state, float animationProgress, CallbackInfo ci) {
		float progress = state.handSwingProgress;
		MinecraftClient client = MinecraftClient.getInstance();
		if (progress <= 0.0F || client.world == null || !(state instanceof PlayerEntityRenderState playerState)
				|| !(client.world.getEntityById(playerState.id) instanceof PlayerEntity player)
				|| player.preferredHand != Hand.MAIN_HAND
				|| !KitchenWeapons.isWeapon(player.getMainHandStack())) {
			return;
		}

		boolean right = player.getMainArm() == Arm.RIGHT;
		int side = right ? 1 : -1;
		ModelPart main = right ? this.rightArm : this.leftArm;
		ModelPart other = right ? this.leftArm : this.rightArm;

		if (player.getMainHandStack().isOf(FryingPanMod.ROLLING_PIN)) {
			// 양손으로 앞으로 밀기
			float[] push = FryingPanAnimation.sample(FryingPanAnimation.PIN_THIRD_PERSON, progress);
			main.pitch = MathHelper.lerp(push[0], main.pitch, push[1]);
			main.yaw = MathHelper.lerp(push[0], main.yaw, -side * push[2]);
			other.pitch = MathHelper.lerp(push[0], other.pitch, push[1]);
			other.yaw = MathHelper.lerp(push[0], other.yaw, side * push[2]);
			ci.cancel();
			return;
		}

		float[] k = FryingPanAnimation.sample(FryingPanAnimation.THIRD_PERSON, progress);
		float weight = k[0];
		main.pitch = MathHelper.lerp(weight, main.pitch, k[1]);
		main.yaw = MathHelper.lerp(weight, main.yaw, side * k[2]);
		main.roll = MathHelper.lerp(weight, main.roll, side * k[3]);
		other.pitch += k[4];
		ci.cancel(); // 바닐라의 옆으로 휘두르기 모션은 생략
	}
}
