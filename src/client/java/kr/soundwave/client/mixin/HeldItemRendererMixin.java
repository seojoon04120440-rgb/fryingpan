package kr.soundwave.client.mixin;

import kr.soundwave.Instruments;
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

/** 1인칭: 악기를 들면 두 손이 악기에 가 있으므로 악기와 두 팔을 직접 그리고, 반대 손 아이템은 그리지 않는다. */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
	@Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
	private void soundwave$render(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
			float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
			VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
		// 왼손 칸의 악기는 긱백에 넣어 등에 메고 있으므로 1인칭에서는 보이지 않는다.
		if (hand == Hand.OFF_HAND && Instruments.isInstrument(item)) {
			// 바이올린·알토 색소폰은 하드케이스에 넣어 왼손에 들고 있다 (오른손이 악기면 등에 멘다).
			if ((item.isOf(kr.soundwave.SoundwaveMod.CONCERT_VIOLIN) || item.isOf(kr.soundwave.SoundwaveMod.ALTO_SAXOPHONE))
					&& !Instruments.isInstrument(player.getMainHandStack())) {
				kr.soundwave.client.SoundwaveClient.renderCaseFirstPerson(player, item, equipProgress, matrices,
						vertexConsumers, light);
			}
			ci.cancel();
			return;
		}
		if (!Instruments.isInstrument(player.getMainHandStack()) || player.isUsingSpyglass()) {
			return;
		}
		if (hand == Hand.MAIN_HAND) {
			SoundwaveClient.renderFirstPerson(player, tickDelta, pitch, equipProgress, matrices, vertexConsumers, light);
		}
		ci.cancel();
	}
}
