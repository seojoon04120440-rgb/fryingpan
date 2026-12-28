package kr.retrochrome.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import java.util.stream.Stream;
import kr.retrochrome.PaintParts;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 원작 꾸미기 화면의 장비 목록에 만티드 스트라이더와 전갈 꼬리를 더한다. */
@Mixin(targets = "com.chromeware.client.cyberware.CustomizePage", remap = false)
public abstract class PaintPageMixin {
   @ModifyExpressionValue(
      method = {"rows", "reset"},
      at = @At(value = "FIELD", target = "Lcom/chromeware/client/cyberware/CustomizePage;ROWS:Ljava/util/List;")
   )
   private List<String> retrochrome$rows(List<String> rows) {
      return Stream.concat(rows.stream(), PaintParts.IMPLANTS.stream()).toList();
   }

   @Inject(method = "implantItem", at = @At("HEAD"), cancellable = true)
   private static void retrochrome$item(String implant, CallbackInfoReturnable<ItemStack> cir) {
      if (PaintParts.of(implant) != null) {
         cir.setReturnValue(RetroChrome.IMPLANTS.get(retrochrome$of(implant)).toStack());
      }
   }

   @Inject(method = "installedImplant", at = @At("HEAD"), cancellable = true)
   private void retrochrome$installed(String implant, CallbackInfoReturnable<Boolean> cir) {
      if (PaintParts.of(implant) != null) {
         cir.setReturnValue(Minecraft.getInstance().player != null && retrochrome$of(implant).installed(Minecraft.getInstance().player));
      }
   }

   private static Retro retrochrome$of(String implant) {
      return implant.equals(PaintParts.TAIL) ? Retro.SCORPION_TAIL : Retro.MANTID_STRIDERS;
   }
}
