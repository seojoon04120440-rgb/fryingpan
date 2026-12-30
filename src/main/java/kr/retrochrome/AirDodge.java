package kr.retrochrome;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** 기동 시스템: 공중에서 한 번, 이동하던 방향으로 몸을 튼다. 땅을 밟으면 다시 쓸 수 있다. */
public final class AirDodge {
   // 엔티티는 번호로 비교되므로, 혼자 하는 월드에서는 내 화면의 나와 서버의 내가 같은 열쇠가 된다. 그래서 따로 둔다.
   private static final Map<Player, Session> CLIENT = new WeakHashMap<>();
   private static final Map<Player, Session> SERVER = new WeakHashMap<>();

   public static void forget(Player player) {
      (player.level().isClientSide() ? CLIENT : SERVER).remove(player);
   }

   private AirDodge() {
   }

   public record Request(float x, float z) implements CustomPacketPayload {
      public static final Type<Request> TYPE = new Type<>(RetroChrome.id("air_dodge"));
      public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC =
         StreamCodec.composite(ByteBufCodecs.FLOAT, Request::x, ByteBufCodecs.FLOAT, Request::z, Request::new);

      @Override
      public Type<Request> type() {
         return TYPE;
      }
   }

   private static final class Session {
      boolean used;
      int readyAt;
      int immuneUntil = Integer.MIN_VALUE;
   }

   private static Map<Player, Session> sessions(Player player) {
      return player.level().isClientSide() ? CLIENT : SERVER;
   }

   private static Session session(Player player) {
      return sessions(player).computeIfAbsent(player, key -> new Session());
   }

   public static void tick(Player player) {
      if (player.onGround() || player.isInWater() || player.onClimbable()) {
         Session session = sessions(player).get(player);
         if (session != null) {
            session.used = false;
         }
      }
   }

   public static boolean ready(Player player) {
      Session session = session(player);
      return !session.used
         && player.tickCount >= session.readyAt
         && !player.onGround()
         && !player.isSpectator()
         && !player.getAbilities().flying
         && !player.isFallFlying()
         && !player.isPassenger()
         && !player.isInWaterOrBubble()
         && !player.isInLava()
         && !player.onClimbable()
         && Retro.MANEUVERING_SYSTEM.active(player);
   }

   /** 양쪽(내 화면, 서버)에서 똑같이 부른다. */
   public static boolean dodge(Player player, double x, double z) {
      double length = Math.sqrt(x * x + z * z);
      if (!(length > 1.0E-4) || !Double.isFinite(length) || !ready(player)) {
         return false;
      }
      Session session = session(player);
      session.used = true;
      session.readyAt = player.tickCount + RetroConfig.ticks(RetroConfig.DASH_COOLDOWN);
      session.immuneUntil = player.tickCount + RetroConfig.ticks(RetroConfig.DASH_IMMUNITY);
      double speed = RetroConfig.get(RetroConfig.DASH_SPEED) / length;
      player.setDeltaMovement(new Vec3(x * speed, Math.max(player.getDeltaMovement().y, 0.16), z * speed));
      player.fallDistance = 0.0F;
      player.hasImpulse = true;
      return true;
   }

   public static boolean immune(Player player) {
      Session session = sessions(player).get(player);
      return session != null && player.tickCount <= session.immuneUntil && session.immuneUntil - player.tickCount < 1000;
   }

   static void serve(ServerPlayer player, Request request) {
      if (dodge(player, request.x(), request.z())) {
         player.causeFoodExhaustion(0.2F);
         player.serverLevel().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.6, player.getZ(), 10, 0.2, 0.25, 0.2, 0.03);
         player.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.0, player.getZ(), 8, 0.25, 0.4, 0.25, 0.1);
         player.level().playSound(null, player.blockPosition(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.5F, 1.5F);
      }
   }
}
