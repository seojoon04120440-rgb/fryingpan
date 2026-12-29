package kr.retrochrome.mixin;

import com.chromeware.cyberware.ArmImplants;
import kr.retrochrome.nano.Nano;
import kr.retrochrome.shotgun.Shotgun;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ArmImplants.class, remap = false)
public abstract class ArmShotgunRetractMixin {
   @Inject(method = "retractAll", at = @At("TAIL"))
   private static void retrochrome$all(LivingEntity player, CallbackInfo ci) {
      Shotgun.retract(player, HumanoidArm.RIGHT);
      Shotgun.retract(player, HumanoidArm.LEFT);
      Nano.retract(player);
   }

   @Inject(method = "retract", at = @At("TAIL"))
   private static void retrochrome$one(LivingEntity player, HumanoidArm side, CallbackInfo ci) {
      Shotgun.retract(player, side);
   }
}
