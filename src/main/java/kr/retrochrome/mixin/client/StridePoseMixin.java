package kr.retrochrome.mixin.client;

import com.chromeware.client.body.RenderedBodyHitboxes;
import com.chromeware.client.cyberware.ArmFirstPerson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import kr.retrochrome.client.strider.StrideAnim;
import kr.retrochrome.strider.Strides;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class StridePoseMixin<T extends LivingEntity, M extends EntityModel<T>> {
   @Shadow
   protected M model;

   /** 원작 모드의 자세까지 끝난 뒤라서 다른 크롬웨어 동작과 부딪히지 않는다. */
   @Inject(
      method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;isBodyVisible(Lnet/minecraft/world/entity/LivingEntity;)Z")
   )
   private void retrochrome$stride(T entity, float yaw, float tick, PoseStack stack, MultiBufferSource buffer, int light, CallbackInfo ci) {
      if (entity instanceof AbstractClientPlayer player && this.model instanceof PlayerModel<?> body && !ArmFirstPerson.applies(player)) {
         StrideAnim.pose(player, body, stack, tick);
         if (StrideAnim.weight(player, tick) > 0.0F) {
            RenderedBodyHitboxes.capture(player, body, stack);
         }
      }
   }

   /** 덮쳐진 상대는 등을 대고 넘어진다. */
   @Inject(method = "setupRotations", at = @At("TAIL"))
   private void retrochrome$topple(T entity, PoseStack stack, float age, float yaw, float tick, float scale, CallbackInfo ci) {
      if (entity.deathTime > 0 || !Strides.toppled(entity)) {
         return;
      }
      float left = entity.getData(Strides.TOPPLED) - entity.level().getGameTime() - tick;
      float down = Math.min(Mth.clamp((30.0F - left) / 5.0F, 0.0F, 1.0F), Mth.clamp(left / 8.0F, 0.0F, 1.0F));
      down = down * down * (3.0F - 2.0F * down);
      stack.translate(0.0F, down * entity.getBbWidth() * 0.22F, -down * entity.getBbHeight() * 0.45F);
      stack.mulPose(Axis.XP.rotationDegrees(down * 88.0F));
   }
}
