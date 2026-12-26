package kr.retrochrome.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import kr.retrochrome.client.strider.StrideAnim;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 두 손으로 땅을 짚는 동안에는 든 물건을 그리지 않는다. */
@Mixin(ItemInHandLayer.class)
public abstract class StrideHandsMixin {
   @Inject(
      method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void retrochrome$empty(
      PoseStack stack, MultiBufferSource buffer, int light, LivingEntity entity, float swing, float amount, float tick, float age, float yaw, float pitch, CallbackInfo ci
   ) {
      if (StrideAnim.weight(entity, tick) > 0.4F) {
         ci.cancel();
      }
   }
}
