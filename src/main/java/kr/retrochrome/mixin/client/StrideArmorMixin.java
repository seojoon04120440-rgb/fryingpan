package kr.retrochrome.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kr.retrochrome.client.strider.StrideAnim;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.sugar.Local;

/** 다리가 바뀌었으니 바지와 장화의 다리 부분은 그리지 않는다. */
@Mixin(HumanoidArmorLayer.class)
public abstract class StrideArmorMixin {
   @WrapOperation(
      method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;FFFFFF)V",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;setPartVisibility(Lnet/minecraft/client/model/HumanoidModel;Lnet/minecraft/world/entity/EquipmentSlot;)V"
      )
   )
   private void retrochrome$legs(
      HumanoidArmorLayer<?, ?, ?> layer, HumanoidModel<?> model, EquipmentSlot slot, Operation<Void> original, @Local(argsOnly = true) LivingEntity entity
   ) {
      original.call(layer, model, slot);
      if ((slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET) && StrideAnim.wears(entity)) {
         model.leftLeg.visible = false;
         model.rightLeg.visible = false;
      }
   }
}
