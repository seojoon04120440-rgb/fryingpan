package kr.hwando.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import kr.hwando.client.render.HwandoRenderer;
import kr.hwando.item.HwandoItem;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
	/** 1인칭: 납도, 발도, 베기, 방어 자세를 통째로 직접 그린다. */
	@Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
	private void hwando_art$firstPerson(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress,
			ItemStack item, float equipProgress, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
		if (hand == Hand.MAIN_HAND && HwandoItem.isHwando(item)) {
			HwandoRenderer.renderFirstPerson(player, tickDelta, item, equipProgress, matrices, vertexConsumers, light);
			ci.cancel();
		}
	}

	/** 3인칭: JSON 모델 대신 곡면 메시. */
	@Inject(method = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V", at = @At("HEAD"), cancellable = true)
	private void hwando_art$thirdPerson(LivingEntity entity, ItemStack stack, ModelTransformationMode renderMode, boolean leftHanded,
			MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
		if (HwandoItem.isHwando(stack) && (renderMode == ModelTransformationMode.THIRD_PERSON_RIGHT_HAND
				|| renderMode == ModelTransformationMode.THIRD_PERSON_LEFT_HAND)) {
			HwandoRenderer.renderInHand(entity, stack, leftHanded, matrices, vertexConsumers, light);
			ci.cancel();
		}
	}
}
