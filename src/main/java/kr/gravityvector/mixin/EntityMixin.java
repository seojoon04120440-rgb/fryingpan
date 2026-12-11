package kr.gravityvector.mixin;

import kr.gravityvector.gravity.Gravity;
import kr.gravityvector.gravity.GravityMath;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 중력이 바뀐 플레이어의 시선·눈 위치를 월드 좌표로 바꾼다.
 * yaw/pitch 는 로컬(중력 기준) 값이므로 시선 벡터를 중력 좌표계로 돌리고,
 * 눈은 "발바닥 면" 에서 중력 반대쪽으로 눈 높이만큼 떨어진 곳에 둔다.
 * 양쪽 사이드에서 같은 계산을 하므로 조준·블록 상호작용·거리 검사가 일치한다.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {
	@Shadow
	public abstract float getStandingEyeHeight();

	@Inject(method = "getRotationVector(FF)Lnet/minecraft/util/math/Vec3d;", at = @At("RETURN"), cancellable = true)
	private void gravityvector$rotateLook(float pitch, float yaw, CallbackInfoReturnable<Vec3d> cir) {
		Direction g = Gravity.of((Entity) (Object) this);
		if (g != Direction.DOWN) cir.setReturnValue(GravityMath.toWorld(g, cir.getReturnValue()));
	}

	@Inject(method = "getEyePos", at = @At("RETURN"), cancellable = true)
	private void gravityvector$eyePos(CallbackInfoReturnable<Vec3d> cir) {
		Entity self = (Entity) (Object) this;
		Direction g = Gravity.of(self);
		if (g == Direction.DOWN) return;
		cir.setReturnValue(self.getPos().add(GravityMath.eyeOffset(self, GravityMath.down(g), getStandingEyeHeight())));
	}

	@Inject(method = "getCameraPosVec", at = @At("RETURN"), cancellable = true)
	private void gravityvector$cameraPos(float tickDelta, CallbackInfoReturnable<Vec3d> cir) {
		Entity self = (Entity) (Object) this;
		Direction g = Gravity.of(self);
		if (g == Direction.DOWN) return;
		float eye = getStandingEyeHeight();
		Vec3d vanilla = cir.getReturnValue();
		Vec3d feet = vanilla.subtract(0, eye, 0);
		cir.setReturnValue(feet.add(GravityMath.eyeOffset(self, GravityMath.down(g), eye)));
	}
}
