package kr.retrochrome.mixin;

import com.chromeware.cyberware.SandevistanImplant;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroConfig;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SandevistanImplant.class, remap = false)
public abstract class SandevistanImplantMixin {
   @ModifyReturnValue(method = "duration", at = @At("RETURN"))
   private static int retrochrome$relay(int duration, LivingEntity user) {
      return user instanceof Player && Retro.NANORELAYS.active(user)
         ? (int)Math.round(duration * (1.0 + RetroConfig.get(RetroConfig.RELAY_DURATION)))
         : duration;
   }
}
