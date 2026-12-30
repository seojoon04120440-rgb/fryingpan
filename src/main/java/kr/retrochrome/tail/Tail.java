package kr.retrochrome.tail;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.RetroConfig;
import kr.retrochrome.strider.Strides;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.joml.Vector3f;

/** 전갈 꼬리. 내가 공격할 때만 같이 찌르고, 세 번째마다 독침을 놓는다. */
@EventBusSubscriber(modid = RetroChrome.ID)
public final class Tail {
   /** 모두에게 보이는 마지막 찌르기. */
   public record Strike(long time, int target, boolean heavy) {
      public static final Strike NONE = new Strike(0L, -1, false);
      static final StreamCodec<RegistryFriendlyByteBuf, Strike> CODEC = StreamCodec.composite(
         ByteBufCodecs.VAR_LONG, Strike::time, ByteBufCodecs.INT, Strike::target, ByteBufCodecs.BOOL, Strike::heavy, Strike::new
      );
   }

   public record Request(int target) implements CustomPacketPayload {
      public static final Type<Request> TYPE = new Type<>(RetroChrome.id("tail"));
      static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.composite(ByteBufCodecs.INT, Request::target, Request::new);

      @Override
      public Type<Request> type() {
         return TYPE;
      }
   }

   private static final class Session {
      long ready;
      long last;
      long land = -1L;
      int hits;
      int target;
      boolean heavy;
   }

   public static final int LIGHT_TICKS = 3;
   public static final int HEAVY_TICKS = 5;
   private static final int COMBO_TICKS = 60;
   private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, RetroChrome.ID);
   private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, RetroChrome.ID);
   public static final Supplier<AttachmentType<Strike>> STRIKE = TYPES.register(
      "tail_strike", () -> AttachmentType.builder(() -> Strike.NONE).sync(Strike.CODEC).build()
   );
   public static final DeferredHolder<MobEffect, MobEffect> VENOM = EFFECTS.register("scorpion_venom", Venom::new);
   private static final Map<Player, Session> SESSIONS = new WeakHashMap<>();

   private Tail() {
   }

   public static void register(IEventBus bus) {
      TYPES.register(bus);
      EFFECTS.register(bus);
   }

   public static void payloads(PayloadRegistrar registrar) {
      registrar.playToServer(Request.TYPE, Request.CODEC, (request, context) -> {
         if (context.player() instanceof ServerPlayer player) {
            serve(player, request.target());
         }
      });
   }

   public static void forget(Player player) {
      SESSIONS.remove(player);
   }

   public static double gap(Player player, Entity target) {
      return Math.sqrt(target.getBoundingBox().distanceToSqr(player.position().add(0.0, player.getBbHeight() * 0.6, 0.0)));
   }

   private static void serve(ServerPlayer player, int id) {
      Entity target = player.level().getEntity(id);
      Strides.Mode mode = Strides.mode(player);
      if (target == null
         || player.isSpectator()
         || !Retro.SCORPION_TAIL.active(player)
         || mode == Strides.Mode.LEAP
         || mode == Strides.Mode.POUNCE
         || !Strides.prey(player, target)
         || gap(player, target) > RetroConfig.get(RetroConfig.TAIL_RANGE) + 1.5) {
         return;
      }
      long now = player.level().getGameTime();
      Session session = SESSIONS.computeIfAbsent(player, key -> new Session());
      if (now < session.ready) {
         return;
      }
      session.hits = now - session.last > COMBO_TICKS ? 1 : session.hits + 1;
      begin(player, session, target, session.hits % 3 == 0, now);
   }

   /** 만티드 스트라이더로 덮친 상대를 마지막에 독침으로 찍는다. */
   public static void finish(ServerPlayer player, LivingEntity target) {
      if (Retro.SCORPION_TAIL.active(player)) {
         Session session = SESSIONS.computeIfAbsent(player, key -> new Session());
         session.hits = 0;
         begin(player, session, target, true, player.level().getGameTime());
      }
   }

   private static void begin(ServerPlayer player, Session session, Entity target, boolean heavy, long now) {
      session.last = now;
      session.ready = now + Math.max(heavy ? HEAVY_TICKS + 1 : LIGHT_TICKS + 1, RetroConfig.ticks(RetroConfig.TAIL_COOLDOWN));
      session.land = now + (heavy ? HEAVY_TICKS : LIGHT_TICKS);
      session.target = target.getId();
      session.heavy = heavy;
      player.setData(STRIKE, new Strike(now, target.getId(), heavy));
      player.level().playSound(null, player.blockPosition(), heavy ? SoundEvents.CROSSBOW_LOADING_END.value() : SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.5F, heavy ? 0.7F : 1.5F);
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent.Post event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         Session session = SESSIONS.get(player);
         if (session != null && session.land >= 0L && player.level().getGameTime() >= session.land) {
            session.land = -1L;
            land(player, session);
         }
      }
   }

   private static void land(ServerPlayer player, Session session) {
      if (!player.isAlive()
         || !(player.level().getEntity(session.target) instanceof LivingEntity target)
         || !target.isAlive()
         || gap(player, target) > RetroConfig.get(RetroConfig.TAIL_RANGE) + 2.5) {
         return;
      }
      target.invulnerableTime = 0;
      boolean hurt = target.hurt(
         player.damageSources().playerAttack(player), RetroConfig.get(session.heavy ? RetroConfig.STING_DAMAGE : RetroConfig.STAB_DAMAGE).floatValue()
      );
      if (hurt) {
         player.setLastHurtMob(target);
         if (session.heavy && target.isAlive()) {
            target.addEffect(new MobEffectInstance(VENOM, RetroConfig.ticks(RetroConfig.VENOM_SECONDS), 0), player);
         }
      }
      double y = target.getY(0.65);
      player.serverLevel().sendParticles(ParticleTypes.CRIT, target.getX(), y, target.getZ(), session.heavy ? 14 : 6, 0.15, 0.15, 0.15, 0.4);
      if (session.heavy) {
         player.serverLevel().sendParticles(
            new DustParticleOptions(new Vector3f(0.62F, 0.95F, 0.2F), 1.2F), target.getX(), y, target.getZ(), 22, 0.3, 0.35, 0.3, 0.0
         );
         player.level().playSound(null, target.blockPosition(), SoundEvents.BEE_STING, SoundSource.PLAYERS, 0.9F, 0.7F);
      }
      player.level().playSound(null, target.blockPosition(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, session.heavy ? 0.9F : 0.45F, session.heavy ? 0.9F : 1.6F);
   }
}
