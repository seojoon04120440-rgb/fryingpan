package kr.retrochrome;

import com.chromeware.cyberware.ImplantEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = RetroChrome.ID)
public final class RetroEffects {
   /** 인덕터가 흡수하는 전기 피해. 데이터팩으로 늘릴 수 있다. */
   public static final TagKey<DamageType> SHOCK = TagKey.create(Registries.DAMAGE_TYPE, RetroChrome.id("shock"));
   public static final String INDUCTOR_CHARGE = "inductor_charge";
   private static final ResourceLocation INDUCTOR_ARMOR = RetroChrome.id("inductor_armor");

   private RetroEffects() {
   }

   @SubscribeEvent(priority = EventPriority.HIGH)
   public static void incoming(LivingIncomingDamageEvent event) {
      DamageSource source = event.getSource();
      if (event.getEntity() instanceof Player victim && !victim.level().isClientSide() && absorbs(victim, source)) {
         event.setCanceled(true);
         return;
      }
      if (source.getEntity() instanceof Player attacker
         && attacker != event.getEntity()
         && attacker.isOnFire()
         && Retro.HEAT_CONVERTER.active(attacker)) {
         event.setAmount(event.getAmount() * (1.0F + RetroConfig.get(RetroConfig.HEAT_DAMAGE).floatValue()));
         if (event.getEntity().level() instanceof ServerLevel level) {
            level.sendParticles(
               ParticleTypes.FLAME, event.getEntity().getX(), event.getEntity().getY(0.6), event.getEntity().getZ(), 6, 0.2, 0.2, 0.2, 0.05
            );
         }
      }
   }

   private static boolean absorbs(Player victim, DamageSource source) {
      if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
         return false;
      }
      if (source.is(NeoForgeMod.POISON_DAMAGE)) {
         return Retro.METABOLIC_EDITOR.active(victim);
      }
      if (source.is(DamageTypes.ON_FIRE)) {
         return Retro.HEAT_CONVERTER.active(victim);
      }
      if (source.is(SHOCK) && Retro.INDUCTOR.active(victim)) {
         charge(victim);
         return true;
      }
      return source.getEntity() != null && source.getEntity() != victim && AirDodge.immune(victim);
   }

   private static void charge(Player victim) {
      ImplantEffects.clock(victim, INDUCTOR_CHARGE, RetroConfig.ticks(RetroConfig.INDUCTOR_SECONDS));
      if (victim.level() instanceof ServerLevel level) {
         level.sendParticles(ParticleTypes.ELECTRIC_SPARK, victim.getX(), victim.getY(0.5), victim.getZ(), 24, 0.35, 0.6, 0.35, 0.3);
         level.playSound(null, victim.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.25F, 1.9F);
      }
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent.Post event) {
      Player player = event.getEntity();
      AirDodge.tick(player);
      if (player.level().isClientSide()) {
         return;
      }
      armor(player);
      MobEffectInstance poison = player.getEffect(MobEffects.POISON);
      if (poison != null && player.tickCount % 20 == 0 && Retro.METABOLIC_EDITOR.active(player)) {
         player.heal((float)(RetroConfig.get(RetroConfig.POISON_HEAL) * (Math.min(poison.getAmplifier(), 4) + 1)));
      }
   }

   private static void armor(Player player) {
      AttributeInstance armor = player.getAttribute(Attributes.ARMOR);
      if (armor == null) {
         return;
      }
      boolean charged = ImplantEffects.state(player).clock(INDUCTOR_CHARGE) > 0 && Retro.INDUCTOR.active(player);
      if (charged != armor.hasModifier(INDUCTOR_ARMOR)) {
         if (charged) {
            armor.addTransientModifier(new AttributeModifier(
               INDUCTOR_ARMOR, RetroConfig.get(RetroConfig.INDUCTOR_ARMOR), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ));
         } else {
            armor.removeModifier(INDUCTOR_ARMOR);
         }
      }
   }

   @SubscribeEvent
   public static void breathe(LivingBreatheEvent event) {
      if (!event.canBreathe() && event.getEntity() instanceof Player player && Retro.SYN_LUNGS.active(player)) {
         int multiplier = RetroConfig.get(RetroConfig.LUNG_BREATH);
         if (player.getAirSupply() > 0 && player.tickCount % multiplier != 0) {
            event.setConsumeAirAmount(0);
         }
      }
   }
}
