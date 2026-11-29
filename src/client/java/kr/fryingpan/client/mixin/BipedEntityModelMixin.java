package kr.fryingpan.client.mixin;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.KitchenWeapons;
import kr.fryingpan.MixerSkills;
import kr.fryingpan.client.FryingPanAnimation;
import kr.fryingpan.client.SpinState;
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
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null || !(state instanceof PlayerEntityRenderState playerState)
				|| !(client.world.getEntityById(playerState.id) instanceof PlayerEntity player)
				|| !KitchenWeapons.isWeapon(player.getMainHandStack())) {
			return;
		}
		boolean mixer = player.getMainHandStack().isOf(FryingPanMod.HAND_MIXER);
		if (mixer || player.getMainHandStack().isOf(FryingPanMod.CULINARY_TORCH)) {
			boolean using = player.isUsingItem() && player.getActiveHand() == Hand.MAIN_HAND;
			boolean grinding = mixer && MixerSkills.isMarkedSpinning(player.getMainHandStack());
			if (using || grinding) {
				// 팔을 보는 방향으로 뻗는다. (평소 좌클릭은 바닐라 모션)
				ModelPart arm = player.getMainArm() == Arm.RIGHT ? this.rightArm : this.leftArm;
				arm.pitch = -MathHelper.HALF_PI + player.getPitch() * MathHelper.RADIANS_PER_DEGREE;
				float aim = ((BipedEntityModel<?>) (Object) this).head.yaw;
				arm.yaw = aim + (player.getMainArm() == Arm.RIGHT ? -0.1F : 0.1F);
				arm.roll = 0.0F;
				if (mixer) {
					arm.pitch += MathHelper.sin(state.age * 2.8F) * 0.07F; // 모터 떨림
				}
				ci.cancel();
			}
			return;
		}
		float progress = state.handSwingProgress;
		float spinning = player.getMainHandStack().isOf(FryingPanMod.ROLLING_PIN)
				? SpinState.progress(playerState.id) : -1.0F;
		if (spinning < 0.0F && (progress <= 0.0F || player.preferredHand != Hand.MAIN_HAND)) {
			return;
		}

		boolean right = player.getMainArm() == Arm.RIGHT;
		int side = right ? 1 : -1;
		ModelPart main = right ? this.rightArm : this.leftArm;
		ModelPart other = right ? this.leftArm : this.rightArm;

		if (spinning >= 0.0F) {
			// 팔을 앞으로 뻗고 오른쪽에서 왼쪽으로 크게 휘두르기
			float weight = MathHelper.clamp(Math.min(spinning, 1.0F - spinning) / 0.15F, 0.0F, 1.0F);
			float yaw = side * (1.5F - 3.0F * spinning);
			main.pitch = MathHelper.lerp(weight, main.pitch, -1.5F);
			main.yaw = MathHelper.lerp(weight, main.yaw, yaw);
			other.pitch = MathHelper.lerp(weight, other.pitch, -1.1F);
			other.yaw = MathHelper.lerp(weight, other.yaw, yaw * 0.6F);
			ci.cancel();
			return;
		}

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
