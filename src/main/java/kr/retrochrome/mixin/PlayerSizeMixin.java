package kr.retrochrome.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import kr.retrochrome.strider.Strides;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 네 발일 때는 웅크린 높이가 되고 눈높이가 내려간다. */
@Mixin(Player.class)
public abstract class PlayerSizeMixin {
   @ModifyReturnValue(method = "getDefaultDimensions", at = @At("RETURN"))
   private EntityDimensions retrochrome$low(EntityDimensions size, Pose pose) {
      Player self = (Player)(Object)this;
      if (self.tickCount > 0 && pose == Pose.STANDING && Strides.mode(self) != Strides.Mode.NONE) {
         return EntityDimensions.scalable(size.width(), 1.5F).withEyeHeight(1.0F);
      }
      return size;
   }
}
