package kr.retrochrome.mixin;

import com.chromeware.cyberware.ImplantEffects;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroConfig;
import kr.retrochrome.strider.Strides;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ImplantEffects.class, remap = false)
public abstract class ImplantEffectsMixin {
   /** 합성 폐: 허기 소모 감소. 원작 능력치 화면의 허기 수치에도 함께 나타난다. */
   @ModifyReturnValue(method = "allExhaustion", at = @At("RETURN"))
   private static float retrochrome$lungs(float amount, LivingEntity user) {
      if (user instanceof Player player && Strides.mode(player) != Strides.Mode.NONE) {
         // 빨라진 거리만큼 더 배고파지지 않게, 시간당 소모를 보통 달리기와 비슷하게 맞춘다.
         amount *= 0.45F;
      }
      return Retro.SYN_LUNGS.active(user) ? amount * (1.0F - RetroConfig.get(RetroConfig.LUNG_HUNGER).floatValue()) : amount;
   }
}
