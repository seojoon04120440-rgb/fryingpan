package kr.retrochrome.nox;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import kr.retrochrome.RetroChrome;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/** 녹스와 TaCZ 를 잇는 곳. TaCZ 가 있을 때만 읽힌다. */
public final class Nox {
   public static final ResourceLocation GUN = RetroChrome.id("nox");

   private Nox() {
   }

   public static void register() {
      NeoForge.EVENT_BUS.addListener(Nox::hurt);
      NeoForge.EVENT_BUS.addListener(Nox::kill);
   }

   public static ItemStack stack() {
      return GunItemBuilder.create().setId(GUN).setAmmoCount(40).setFireMode(FireMode.AUTO).setAmmoInBarrel(true).build();
   }

   private static void hurt(EntityHurtByGunEvent.Post event) {
      if (event.getLogicalSide().isServer() && GUN.equals(event.getGunId()) && event.getAttacker() instanceof Player source && event.getHurtEntity() instanceof LivingEntity host) {
         Blackwall.hit(source, host, event.isHeadShot());
      }
   }

   private static void kill(EntityKillByGunEvent event) {
      if (event.getLogicalSide().isServer() && GUN.equals(event.getGunId()) && event.getAttacker() instanceof Player source && event.getKilledEntity() != null) {
         Blackwall.killed(source, event.getKilledEntity());
      }
   }
}
