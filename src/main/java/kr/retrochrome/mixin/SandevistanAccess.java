package kr.retrochrome.mixin;

import com.chromeware.sandevistan.Sandevistan;
import com.chromeware.sandevistan.TimeField;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = Sandevistan.class, remap = false)
public interface SandevistanAccess {
   @Accessor("FIELDS")
   static Map<UUID, TimeField> retrochrome$fields() {
      throw new AssertionError();
   }

   @Accessor("AUTOMATIC_ENDS")
   static Map<UUID, Long> retrochrome$ends() {
      throw new AssertionError();
   }

   @Invoker("place")
   static void retrochrome$place(LivingEntity owner, TimeField field) {
      throw new AssertionError();
   }
}
