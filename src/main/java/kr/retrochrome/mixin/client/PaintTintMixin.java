package kr.retrochrome.mixin.client;

import com.chromeware.client.cyberware.ImplantTint;
import java.util.List;
import kr.retrochrome.PaintParts;
import kr.retrochrome.client.ImplantPaint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ImplantTint.class, remap = false)
public abstract class PaintTintMixin {
   @Inject(method = "parts", at = @At("HEAD"), cancellable = true)
   private static void retrochrome$parts(String implant, CallbackInfoReturnable<List<String>> cir) {
      List<String> parts = PaintParts.of(implant);
      if (parts != null) {
         cir.setReturnValue(parts);
      }
   }

   @Inject(method = "group", at = @At("HEAD"), cancellable = true)
   private static void retrochrome$group(String implant, String part, CallbackInfoReturnable<List<String>> cir) {
      if (PaintParts.of(implant) != null) {
         cir.setReturnValue(List.of(part));
      }
   }

   @Inject(method = "defaultColor", at = @At("HEAD"), cancellable = true)
   private static void retrochrome$original(String implant, String part, CallbackInfoReturnable<Integer> cir) {
      if (PaintParts.of(implant) != null) {
         cir.setReturnValue(ImplantPaint.original(implant, part));
      }
   }
}
