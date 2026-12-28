package kr.retrochrome.mixin.client;

import com.chromeware.client.cyberware.ColorEditor;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.stream.IntStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 원작 프리셋에 없는 흰색, 검은색, 주황색 등을 더한다. */
@Mixin(value = ColorEditor.class, remap = false)
public abstract class PaintPresetMixin {
   @ModifyExpressionValue(method = "<clinit>", at = @At(value = "FIELD", target = "Lcom/chromeware/cyberware/ImplantColors;PRESETS:[I"))
   private static int[] retrochrome$presets(int[] presets) {
      return IntStream.concat(IntStream.of(presets), IntStream.of(0xF6F6EE, 0x0E0F12, 0xF2851F, 0xE03131, 0xF5C71A, 0x2F6FE0, 0x8B45D6)).toArray();
   }
}
