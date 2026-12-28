package kr.retrochrome.mixin;

import com.chromeware.config.ChromewareConfig;
import com.chromeware.cyberware.ArmHardware;
import com.chromeware.cyberware.ArmImplants;
import com.chromeware.cyberware.Installing;
import com.chromeware.cyberware.InventoryImplants;
import com.chromeware.surgery.Sockets;
import com.chromeware.surgery.Surgery;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import kr.retrochrome.shotgun.Shotgun;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 원작의 설치 과정이 샷건을 팔 장비로 알아보고, 원작 팔 장비와 같은 자리에 단다. */
@Mixin(value = Installing.class, remap = false)
public abstract class ArmShotgunInstallMixin {
   @ModifyReturnValue(method = "supported", at = @At("RETURN"))
   private static boolean retrochrome$supported(boolean supported, ItemStack item) {
      return supported || Shotgun.is(item);
   }

   @Inject(method = "installHeld", at = @At("HEAD"), cancellable = true)
   private static void retrochrome$install(Player player, CallbackInfo ci) {
      ItemStack held = Installing.supported(player.getMainHandItem()) ? player.getMainHandItem() : player.getOffhandItem();
      // 서버가 막아 둔 장비면 원작이 안내하게 둔다.
      if (!Shotgun.is(held) || ChromewareConfig.disabled(held)) {
         return;
      }
      ci.cancel();
      HumanoidArm side = ArmImplants.installSide(player, held);
      ItemStack clash = Sockets.clash(player, held, new Surgery.Removal(-1, side == HumanoidArm.LEFT ? 1 : 0));
      if (clash.isEmpty()) {
         ArmHardware.installHeld(player, Shotgun::is, true);
      } else {
         player.displayClientMessage(InventoryImplants.incompatible(held, clash), true);
      }
   }
}
