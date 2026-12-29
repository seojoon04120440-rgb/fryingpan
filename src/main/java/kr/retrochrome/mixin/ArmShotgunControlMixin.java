package kr.retrochrome.mixin;

import com.chromeware.cyberware.ArmImplants;
import com.chromeware.compat.guns.GunCyberware;
import com.chromeware.cyberware.DisabledNotice;
import com.chromeware.cyberware.ArmControls;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import kr.retrochrome.nano.Nano;
import kr.retrochrome.shotgun.Shotgun;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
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

   @Unique
   private static boolean retrochrome$swapping;

   /** 웅크리고 누르면 팔 장비와 나노 칼날을 바로 맞바꾼다. 나노를 골라 둔 동안에는 그냥 눌러도 나노가 나온다. */
   @Inject(method = "toggle", at = @At("HEAD"), cancellable = true)
   private static void retrochrome$swap(Player player, CallbackInfo ci) {
      if (player.level().isClientSide() || retrochrome$swapping || !Nano.switchable(player) || DisabledNotice.blocked(player)) {
         return;
      }
      boolean swap = player.isShiftKeyDown();
      boolean open = ArmControls.anyDeployed(player);
      if (!swap && (open || !Nano.state(player).over()) || GunCyberware.holdingGun(player)) {
         return;
      }
      ci.cancel();
      if (swap) {
         if (open) {
            ArmImplants.retractAll(player);
         }
         Nano.swap(player);
      }
      if (Nano.state(player).over()) {
         Nano.deploy(player);
      } else {
         retrochrome$swapping = true;
         try {
            ArmControls.toggle(player);
         } finally {
            retrochrome$swapping = false;
         }
      }
   }

   @Inject(method = "toggle", at = @At(value = "INVOKE", target = "Lcom/chromeware/mantis/MantisImplant;toggle(Lnet/minecraft/world/entity/LivingEntity;)V"))
   private static void retrochrome$deploy(Player player, CallbackInfo ci) {
      Shotgun.deploy(player);
      Nano.deploy(player);
   }
}
