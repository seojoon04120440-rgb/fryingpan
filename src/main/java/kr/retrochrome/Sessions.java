package kr.retrochrome;

import kr.retrochrome.jaw.Jaw;
import kr.retrochrome.nano.Nano;
import kr.retrochrome.strider.Strides;
import kr.retrochrome.tail.Tail;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * 되살아난 플레이어는 새 객체이지만 번호가 같아서 옛 기록을 물려받는다.
 * 옛 객체가 치워지는 순간 기록이 갑자기 사라지므로, 되살아날 때와 나갈 때 깨끗이 지운다.
 */
@EventBusSubscriber(modid = RetroChrome.ID)
public final class Sessions {
   private Sessions() {
   }

   @SubscribeEvent
   public static void clone(PlayerEvent.Clone event) {
      forget(event.getOriginal());
   }

   @SubscribeEvent
   public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
      forget(event.getEntity());
   }

   private static void forget(Player player) {
      Strides.forget(player);
      Tail.forget(player);
      Jaw.forget(player);
      Nano.forget(player);
      AirDodge.forget(player);
   }
}
