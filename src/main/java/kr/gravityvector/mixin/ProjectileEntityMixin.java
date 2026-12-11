package kr.gravityvector.mixin;

import kr.gravityvector.gravity.Gravity;
import kr.gravityvector.gravity.GravityMath;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 벽/천장에 선 플레이어가 쏜 화살·눈덩이 등이 화면 조준 방향으로 날아가게. */
@Mixin(ProjectileEntity.class)
public abstract class ProjectileEntityMixin {
	@Shadow
	public abstract void setVelocity(double x, double y, double z, float speed, float divergence);

	@Inject(method = "setVelocity(Lnet/minecraft/entity/Entity;FFFFF)V", at = @At("HEAD"), cancellable = true)
	private void gravityvector$aim(Entity shooter, float pitch, float yaw, float roll, float speed, float divergence,
								   CallbackInfo ci) {
		Direction g = Gravity.of(shooter);
		if (g == Direction.DOWN) return;
		Entity self = (Entity) (Object) this;
		Vec3d down = GravityMath.down(g);
		Vec3d dir = GravityMath.toWorld(g, GravityMath.lookVector(pitch + roll, yaw));
		Vec3d from = shooter.getEyePos().add(down.multiply(0.1));
		self.setPosition(from.x, from.y, from.z);
		setVelocity(dir.x, dir.y, dir.z, speed, divergence);
		Vec3d sv = shooter.getVelocity();
		if (shooter.isOnGround()) sv = sv.subtract(down.multiply(sv.dotProduct(down)));
		self.setVelocity(self.getVelocity().add(sv));
		ci.cancel();
	}
}
