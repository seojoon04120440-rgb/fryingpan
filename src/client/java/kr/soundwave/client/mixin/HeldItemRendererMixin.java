package kr.soundwave.client.mixin;

import kr.soundwave.SoundwaveMod;
import kr.soundwave.client.SoundwaveClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1인칭: 기타를 들면 두 손이 기타에 가 있으므로 기타와 두 팔을 직접 그리고, 반대 손 아이템은 그리지 않는다. */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
	@Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
	private void soundwave$render(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
			float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
			VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
		// 왼손 칸의 기타는 긱백에 넣어 등에 메고 있으므로 1인칭에서는 보이지 않는다.
		if (hand == Hand.OFF_HAND && item.isOf(SoundwaveMod.DISTORTION_GUITAR)) {
			ci.cancel();
			return;
		}
		if (!player.getMainHandStack().isOf(SoundwaveMod.DISTORTION_GUITAR) || player.isUsingSpyglass()) {
			return;
		}
		if (hand == Hand.MAIN_HAND) {
			SoundwaveClient.renderFirstPerson(player, tickDelta, pitch, equipProgress, matrices, vertexConsumers, light);
		}
		ci.cancel();
	}
}
