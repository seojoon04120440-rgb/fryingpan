package kr.retrochrome.mixin;

import com.chromeware.cyberware.Implant;
import com.chromeware.sandevistan.Sandevistan;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroConfig;
import kr.retrochrome.SynapticAccelerator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Sandevistan.class, remap = false)
public abstract class SandevistanMixin {
   /** 케렌지코프 부스트 시스템: 감속을 더 세게. */
   @ModifyExpressionValue(method = "automatic", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(III)I"))
   private static int retrochrome$boost(int slowdown, @Local(argsOnly = true) ServerPlayer player, @Local(argsOnly = true) Implant implant) {
      return implant == Implant.KERENZIKOV && Retro.KERENZIKOV_BOOST_SYSTEM.active(player)
         ? Math.max(slowdown, Math.min(95, slowdown + RetroConfig.get(RetroConfig.BOOST_SLOWDOWN)))
         : slowdown;
   }

   /** 나노릴레이: 케렌지코프를 더 오래. */
   @ModifyExpressionValue(
      method = "automatic",
      at = @At(value = "INVOKE", target = "Lcom/chromeware/config/ImplantSettings;duration(Lnet/minecraft/world/entity/Entity;Ljava/lang/String;I)I")
   )
   private static int retrochrome$relay(int duration, @Local(argsOnly = true) ServerPlayer player, @Local(argsOnly = true) Implant implant) {
      return implant == Implant.KERENZIKOV && Retro.NANORELAYS.active(player)
         ? (int)Math.round(duration * (1.0 + RetroConfig.get(RetroConfig.RELAY_DURATION)))
         : duration;
   }

   /** 시냅스 가속기가 만든 시간장은 리벌서 자리를 빌려 쓰므로, 장치 확인에 함께 답한다. */
   @WrapOperation(
      method = "pre",
      at = @At(value = "INVOKE", target = "Lcom/chromeware/cyberware/Implant;active(Lnet/minecraft/world/entity/LivingEntity;)Z")
   )
   private static boolean retrochrome$keep(Implant implant, LivingEntity owner, Operation<Boolean> original) {
      return original.call(implant, owner) || implant == Implant.REVULSOR && SynapticAccelerator.running(owner);
   }
}
