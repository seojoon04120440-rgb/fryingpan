package kr.gravityvector.mixin;

import kr.gravityvector.gravity.Gravity;
import kr.gravityvector.gravity.GravityPhysics;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 중력이 바뀐 플레이어는 바닐라 이동/점프 대신 {@link GravityPhysics} 를 쓴다. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin extends Entity {
	@Shadow
	protected boolean jumping;

	@Shadow
	public abstract float getMovementSpeed();

	@Shadow
	protected abstract float getOffGroundSpeed();

	@Shadow
	public abstract float getJumpBoostVelocityModifier();

	@Shadow
	public abstract void updateLimbs(boolean flutter);

	protected LivingEntityMixin(EntityType<?> type, World world) {
		super(type, world);
	}

	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void gravityvector$travel(Vec3d input, CallbackInfo ci) {
		if (!((Object) this instanceof PlayerEntity p)) return;
		Direction g = Gravity.of(p);
		if (g == Direction.DOWN || GravityPhysics.useVanilla(p)) return;
		if (!p.isLogicalSideForUpdatingMovement()) return; // 바닐라도 이 경우엔 이동을 계산하지 않는다
		GravityPhysics.travel(p, g, input, getMovementSpeed(), getOffGroundSpeed(), jumping, getJumpBoostVelocityModifier());
		updateLimbs(false);
		ci.cancel();
	}

	/** 바닐라 점프(+Y)는 막는다. 점프는 GravityPhysics 가 중력 반대 방향으로 처리. */
	@Inject(method = "jump", at = @At("HEAD"), cancellable = true)
	private void gravityvector$jump(CallbackInfo ci) {
		if ((Object) this instanceof PlayerEntity p && Gravity.isShifted(p) && !GravityPhysics.useVanilla(p)) {
			ci.cancel();
		}
	}
}
