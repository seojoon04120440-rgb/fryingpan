package kr.chainsaw.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import kr.chainsaw.client.CutsceneClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;

/** 각성 컷신 동안 카메라를 쓰레기통 밖 자리로 옮긴다. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	protected abstract void setPos(double x, double y, double z);

	@Shadow
	protected abstract void setRotation(float yaw, float pitch);

	@Inject(method = "update", at = @At("TAIL"))
	private void chainsawman$cutscene(CallbackInfo ci) {
		if (!CutsceneClient.isActive()) {
			return;
		}
		float partial = MinecraftClient.getInstance().getRenderTickCounter().getTickDelta(false);
		CutsceneClient.Shot shot = CutsceneClient.shot(partial);
		if (shot != null) {
			setRotation(shot.yaw(), shot.pitch());
			setPos(shot.x(), shot.y(), shot.z());
		}
	}
}
