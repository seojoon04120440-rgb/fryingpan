package kr.retrochrome.mixin;

import com.chromeware.surgery.Surgery;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import kr.retrochrome.shotgun.Shotgun;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Surgery.class, remap = false)
public abstract class ArmShotgunSlotMixin {
   @ModifyReturnValue(method = "armHardware", at = @At("RETURN"))
   private static boolean retrochrome$arm(boolean arm, ItemStack stack) {
      return arm || Shotgun.is(stack);
   }
}
