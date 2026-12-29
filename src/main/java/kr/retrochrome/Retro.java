package kr.retrochrome;

import com.chromeware.cyberware.ImplantCategory;
import com.chromeware.cyberware.ImplantEffects;
import com.chromeware.cyberware.Loadout;
import kr.retrochrome.shotgun.Shotgun;
import com.chromeware.netrunning.Netrunning;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** 이 애드온이 더하는 크롬웨어 목록. */
public enum Retro {
   KERENZIKOV_BOOST_SYSTEM(ImplantCategory.FRONTAL_CORTEX, 8),
   NANORELAYS(ImplantCategory.NERVOUS_SYSTEM, 10),
   SYNAPTIC_ACCELERATOR(ImplantCategory.NERVOUS_SYSTEM, 20),
   MANEUVERING_SYSTEM(ImplantCategory.NERVOUS_SYSTEM, 14),
   METABOLIC_EDITOR(ImplantCategory.CIRCULATORY, 16),
   SYN_LUNGS(ImplantCategory.CIRCULATORY, 10),
   HEAT_CONVERTER(ImplantCategory.INTEGUMENTARY_SYSTEM, 16),
   INDUCTOR(ImplantCategory.INTEGUMENTARY_SYSTEM, 12),
   MANTID_STRIDERS(ImplantCategory.LEGS, 24),
   SCORPION_TAIL(ImplantCategory.SKELETON, 22),
   HOLO_MANDIBLES(ImplantCategory.FACE, 18),
   ARM_SHOTGUN(ImplantCategory.HANDS, 20),
   NANO_CORE(ImplantCategory.CIRCULATORY, 26);

   public final ImplantCategory category;
   public final int defaultCapacity;
   public final String id = this.name().toLowerCase(Locale.ROOT);

   Retro(ImplantCategory category, int capacity) {
      this.category = category;
      this.defaultCapacity = capacity;
   }

   public static Retro of(ItemStack stack) {
      if (stack.isEmpty()) {
         return null;
      }
      ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
      if (!key.getNamespace().equals(RetroChrome.ID)) {
         return null;
      }
      for (Retro retro : values()) {
         if (retro.id.equals(key.getPath())) {
            return retro;
         }
      }
      return null;
   }

   /** 칸이 아니라 팔에 직접 다는 장비인가. */
   public boolean arm() {
      return this == ARM_SHOTGUN;
   }

   public int capacity() {
      return RetroConfig.capacity(this);
   }

   public boolean installed(LivingEntity user) {
      return this.arm() ? Shotgun.installed(user) : Loadout.get(user).has(this.id);
   }

   /** 설치돼 있고, 몸이 멀쩡하고, 해킹으로 고장 나지 않았을 때만 참. */
   public boolean active(LivingEntity user) {
      return this.installed(user) && ImplantEffects.functional(user, this.category) && !Netrunning.broken(user, this.id);
   }
}
