package kr.retrochrome.mixin;

import com.chromeware.cyberware.CyberwareStats;
import kr.retrochrome.Retro;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CyberwareStats.class, remap = false)
public abstract class CyberwareStatsMixin {
   @Inject(method = "get", at = @At("HEAD"), cancellable = true)
   private static void retrochrome$capacity(ItemStack item, CallbackInfoReturnable<CyberwareStats.Stats> result) {
      Retro retro = Retro.of(item);
      if (retro != null) {
         result.setReturnValue(new CyberwareStats.Stats(retro.capacity(), 0));
      }
   }
}
