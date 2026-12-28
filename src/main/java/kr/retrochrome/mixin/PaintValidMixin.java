package kr.retrochrome.mixin;

import com.chromeware.cyberware.ImplantColors;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import kr.retrochrome.PaintParts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ImplantColors.class, remap = false)
public abstract class PaintValidMixin {
   @ModifyReturnValue(method = "valid", at = @At("RETURN"))
   private static boolean retrochrome$valid(boolean valid, String key) {
      return valid || PaintParts.valid(key);
   }
}
