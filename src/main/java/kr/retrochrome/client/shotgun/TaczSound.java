package kr.retrochrome.client.shotgun;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.client.sound.SoundPlayManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** 쏜 사람에게 들리는 쇼티 샷건 소리. TaCZ 가 있을 때만 읽힌다. */
final class TaczSound {
   private static final ResourceLocation GUN = ResourceLocation.fromNamespaceAndPath("tacz", "db_short");

   private TaczSound() {
   }

   static void shoot(LocalPlayer player) {
      ItemStack gun = GunItemBuilder.create().setId(GUN).build();
      TimelessAPI.getGunDisplay(gun).ifPresent(
         display -> TimelessAPI.getCommonGunIndex(GUN).ifPresent(index -> SoundPlayManager.playShootSound(player, display, index.getGunData()))
      );
   }
}
