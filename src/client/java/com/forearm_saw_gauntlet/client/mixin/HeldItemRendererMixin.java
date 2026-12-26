package com.forearm_saw_gauntlet.client.mixin;

import com.forearm_saw_gauntlet.client.render.FirstPersonGauntlets;
import com.forearm_saw_gauntlet.item.ForearmSawGauntletItem;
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

/** 1인칭에서는 아이템을 드는 대신 두 팔에 찬 건틀릿을 직접 그린다. */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
	@Inject(method = "renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FFLnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
			at = @At("HEAD"), cancellable = true)
	private void forearmSaw$firstPerson(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress,
			MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
		if (hand == Hand.MAIN_HAND && item.getItem() instanceof ForearmSawGauntletItem) {
			FirstPersonGauntlets.render(player, tickDelta, swingProgress, equipProgress, matrices, consumers, light);
			ci.cancel();
		}
	}
}
