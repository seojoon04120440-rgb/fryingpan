package kr.retrochrome.mixin;

import com.chromeware.cyberware.ImplantDisplay;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import kr.retrochrome.PaintParts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 꾸미기 화면에서 다리와 꼬리의 모습을 끌 수 있게 한다. */
@Mixin(value = ImplantDisplay.class, remap = false)
public abstract class HideModelMixin {
   @ModifyReturnValue(method = "allowed", at = @At("RETURN"))
   private static int retrochrome$allowed(int flags, String implant) {
      return PaintParts.of(implant) != null ? flags | ImplantDisplay.HIDDEN : flags;
   }
}
