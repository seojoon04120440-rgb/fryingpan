package kr.retrochrome.mixin;

import com.chromeware.cyberware.InventoryImplants;
import kr.retrochrome.Retro;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 원작의 수술 의자·메뉴·기계 팔이 이 애드온의 아이템도 임플란트로 알아보게 한다. */
@Mixin(value = InventoryImplants.class, remap = false)
public abstract class InventoryImplantsMixin {
   @Inject(method = "supported", at = @At("HEAD"), cancellable = true)
   private static void retrochrome$supported(ItemStack item, CallbackInfoReturnable<Boolean> result) {
      Retro retro = Retro.of(item);
      if (retro != null && !retro.arm()) {
         result.setReturnValue(true);
      }
   }

   @Inject(method = "category", at = @At("HEAD"), cancellable = true)
   private static void retrochrome$category(ItemStack held, CallbackInfoReturnable<Integer> result) {
      Retro retro = Retro.of(held);
      if (retro != null && !retro.arm()) {
         result.setReturnValue(retro.category.index);
      }
   }
}
