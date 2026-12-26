package kr.retrochrome;

import com.chromeware.cyberware.ImplantCooldowns;
import com.chromeware.cyberware.ImplantEffects;
import com.chromeware.cyberware.QuantumTuner;
import com.chromeware.sandevistan.Blink;
import com.chromeware.sandevistan.Sandevistan;
import com.chromeware.sandevistan.TimeField;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import kr.retrochrome.mixin.SandevistanAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** 적이 나를 새로 노리는 순간 짧게 시간을 늦춘다. */
@EventBusSubscriber(modid = RetroChrome.ID)
public final class SynapticAccelerator {
   public static final String COOLDOWN = "synaptic_accelerator_cooldown";
   private static final Map<UUID, Long> ENDS = new HashMap<>();

   private SynapticAccelerator() {
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public static void spotted(LivingChangeTargetEvent event) {
      if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player
         && event.getEntity() instanceof Mob mob
         && mob.getTarget() != player
         && !player.getAbilities().invulnerable) {
         start(player);
      }
   }

   public static boolean start(ServerPlayer player) {
      if (!player.isAlive()
         || player.isSpectator()
         || !Retro.SYNAPTIC_ACCELERATOR.active(player)
         || ImplantEffects.state(player).clock(COOLDOWN) > 0
         || SandevistanAccess.retrochrome$fields().containsKey(player.getUUID())
         || Blink.active(player)) {
         return false;
      }
      int slowdown = RetroConfig.get(RetroConfig.ACCELERATOR_SLOWDOWN);
      long now = Sandevistan.serverTicks();
      long end = now + RetroConfig.ticks(RetroConfig.ACCELERATOR_SECONDS);
      ENDS.put(player.getUUID(), end);
      SandevistanAccess.retrochrome$ends().put(player.getUUID(), end);
      SandevistanAccess.retrochrome$place(player, new TimeField(
         player.getUUID(), player.level().dimension(),
         player.getX(), player.getY() + player.getBbHeight() * 0.5, player.getZ(),
         Sandevistan.RADIUS, slowdown, now, TimeField.REVULSOR, false, slowdown
      ));
      ImplantEffects.clock(player, COOLDOWN, QuantumTuner.duration(player, RetroConfig.ticks(RetroConfig.ACCELERATOR_COOLDOWN)));
      ImplantCooldowns.fullyUsed(player, RetroChrome.id(Retro.SYNAPTIC_ACCELERATOR.id));
      player.level().playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.5F, 1.8F);
      return true;
   }

   /** 원작의 시간장 관리 코드가 "이 장치가 아직 있나"를 물을 때 쓴다. */
   public static boolean running(LivingEntity owner) {
      Long end = ENDS.get(owner.getUUID());
      return end != null && end >= Sandevistan.serverTicks() && Retro.SYNAPTIC_ACCELERATOR.active(owner);
   }

   @SubscribeEvent
   public static void stopped(ServerStoppedEvent event) {
      ENDS.clear();
   }
}
