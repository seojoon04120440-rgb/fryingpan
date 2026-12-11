package kr.gravityvector.mixin.client;

import kr.gravityvector.client.ClientGravity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 중력 좌표계에 맞춰 카메라 위치·방향을 다시 잡는다.
 * 월드 방향 쿼터니언을 yaw/pitch/roll 로 분해해 yaw·pitch 는 카메라에, roll 은 GameRendererMixin 으로 넘긴다.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private float cameraY;
	@Shadow
	private float lastCameraY;

	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	@Shadow
	protected abstract void setPos(Vec3d pos);

	@Shadow
	protected abstract void moveBy(double x, double y, double z);

	@Shadow
	private double clipToSpace(double desiredCameraDistance) {
		throw new AssertionError();
	}

	@Inject(method = "update", at = @At("TAIL"))
	private void gravityvector$update(BlockView area, Entity focused, boolean thirdPerson, boolean inverseView,
									  float tickDelta, CallbackInfo ci) {
		ClientGravity.roll = 0f;
		if (!(focused instanceof PlayerEntity p) || p.isSleeping()) return;
		float yaw = focused.getYaw(tickDelta);
		float pitch = focused.getPitch(tickDelta);
		if (thirdPerson && inverseView) {
			yaw += 180f;
			pitch = -pitch;
		}
		float now = ClientGravity.now(tickDelta);
		boolean me = p == MinecraftClient.getInstance().player;
		if (!ClientGravity.isActive(p, now)) {
			if (me) ClientGravity.rememberCamera(ClientGravity.localOrientation(yaw, pitch));
			return;
		}

		Quaternionf world = ClientGravity.cameraOrientation(p, yaw, pitch, now);
		if (me) ClientGravity.rememberCamera(world);
		Vector3f e = world.getEulerAnglesYXZ(new Vector3f());
		setRotation(-e.y * MathHelper.DEGREES_PER_RADIAN, e.x * MathHelper.DEGREES_PER_RADIAN);
		ClientGravity.roll = e.z;

		double x = MathHelper.lerp(tickDelta, focused.prevX, focused.getX());
		double y = MathHelper.lerp(tickDelta, focused.prevY, focused.getY());
		double z = MathHelper.lerp(tickDelta, focused.prevZ, focused.getZ());
		float eye = MathHelper.lerp(tickDelta, lastCameraY, cameraY);
		setPos(new Vec3d(x, y, z).add(ClientGravity.eyeOffset(p, eye, now)));
		if (thirdPerson) moveBy(-clipToSpace(4.0), 0.0, 0.0);
	}
}
