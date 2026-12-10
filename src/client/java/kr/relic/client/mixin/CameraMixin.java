package kr.relic.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import kr.relic.client.cutscene.DrawCutsceneClient;
import kr.relic.client.cutscene.ScreenShake;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;

/** 컷신 카메라(발도·진화)와 화면 흔들림 */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	protected abstract void setPos(double x, double y, double z);

	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	@Shadow
	public abstract float getYaw();

	@Shadow
	public abstract float getPitch();

	@Inject(method = "update", at = @At("TAIL"))
	private void relicblade$camera(CallbackInfo ci) {
		float partial = MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(false);
		DrawCutsceneClient.Shot shot = DrawCutsceneClient.shot(partial);
		if (shot != null) {
			setPos(shot.x(), shot.y(), shot.z());
			setRotation(shot.yaw(), shot.pitch());
		}
		float[] shake = ScreenShake.offset(partial);
		if (shake != null) {
			setRotation(getYaw() + shake[0], getPitch() + shake[1]);
		}
	}
}
