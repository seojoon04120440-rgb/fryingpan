package kr.retrochrome.mixin;

import com.chromeware.cyberware.ArmControls;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import kr.retrochrome.nano.Nano;
import kr.retrochrome.shotgun.Shotgun;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 원작 팔 전개 키 하나로 샷건도 펴고 접는다. */
@Mixin(value = ArmControls.class, remap = false)
public abstract class ArmShotgunControlMixin {
   @ModifyReturnValue(method = "deployable", at = @At("RETURN"))
   private static boolean retrochrome$deployable(boolean value, Player player) {
      return value || Shotgun.available() && Shotgun.installed(player) || Nano.deployable(player);
   }

   @ModifyReturnValue(method = "anyDeployed", at = @At("RETURN"))
   private static boolean retrochrome$any(boolean value, Player player) {
      return value || Shotgun.out(player) || Nano.out(player);
   }

   @ModifyReturnValue(method = "deployedOn", at = @At("RETURN"))
   private static boolean retrochrome$on(boolean value, LivingEntity player, HumanoidArm side) {
      return value || Shotgun.out(player, side) || Nano.out(player, side);
   }

   @Inject(method = "toggle", at = @At(value = "INVOKE", target = "Lcom/chromeware/mantis/MantisImplant;toggle(Lnet/minecraft/world/entity/LivingEntity;)V"))
   private static void retrochrome$deploy(Player player, CallbackInfo ci) {
      Shotgun.deploy(player);
      Nano.deploy(player);
   }
}
