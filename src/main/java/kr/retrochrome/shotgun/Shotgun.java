package kr.retrochrome.shotgun;

import com.chromeware.cyberware.ArmHardware;
import com.chromeware.cyberware.ArmImplants;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.function.Supplier;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.RetroConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** 팔뚝에 숨은 쌍열 샷건. 팔마다 두 발씩 들어가고, 비면 스스로 채운다. */
@EventBusSubscriber(modid = RetroChrome.ID)
public final class Shotgun {
   public static final int SHELLS = 2;
   private static final boolean TACZ = ModList.get().isLoaded("tacz");

   /** 한 팔의 상태. fired 와 loading 은 게임 시간이고, loading 이 음수면 급탄 중이 아니다. */
   public record Barrel(boolean out, int shells, long fired, long loading) {
      public static final Barrel EMPTY = new Barrel(false, 0, -1000L, -1L);
      static final Codec<Barrel> CODEC = RecordCodecBuilder.create(
         instance -> instance.group(Codec.INT.fieldOf("shells").forGetter(Barrel::shells)).apply(instance, shells -> new Barrel(false, shells, -1000L, -1L))
      );
      static final StreamCodec<ByteBuf, Barrel> STREAM = StreamCodec.composite(
         ByteBufCodecs.BOOL, Barrel::out, ByteBufCodecs.VAR_INT, Barrel::shells, ByteBufCodecs.VAR_LONG, Barrel::fired, ByteBufCodecs.VAR_LONG, Barrel::loading, Barrel::new
      );
   }

   public record Pair(Barrel left, Barrel right) {
      public static final Pair EMPTY = new Pair(Barrel.EMPTY, Barrel.EMPTY);
      static final Codec<Pair> CODEC = RecordCodecBuilder.create(
         instance -> instance.group(Barrel.CODEC.fieldOf("left").forGetter(Pair::left), Barrel.CODEC.fieldOf("right").forGetter(Pair::right)).apply(instance, Pair::new)
      );
      static final StreamCodec<ByteBuf, Pair> STREAM = StreamCodec.composite(Barrel.STREAM, Pair::left, Barrel.STREAM, Pair::right, Pair::new);

      public Barrel get(HumanoidArm side) {
         return side == HumanoidArm.LEFT ? this.left : this.right;
      }

      Pair with(HumanoidArm side, Barrel barrel) {
         return side == HumanoidArm.LEFT ? new Pair(barrel, this.right) : new Pair(this.left, barrel);
      }
   }

   public record Request(boolean left) implements CustomPacketPayload {
      public static final Type<Request> TYPE = new Type<>(RetroChrome.id("shotgun"));
      static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Request::left, Request::new);

      @Override
      public Type<Request> type() {
         return TYPE;
      }
   }

   private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, RetroChrome.ID);
   public static final Supplier<AttachmentType<Pair>> STATE = TYPES.register(
      "shotgun", () -> AttachmentType.builder(() -> Pair.EMPTY).serialize(Pair.CODEC).sync(Pair.STREAM).build()
   );

   private Shotgun() {
   }

   public static void register(IEventBus bus) {
      TYPES.register(bus);
   }

   public static void payloads(PayloadRegistrar registrar) {
      registrar.playToServer(Request.TYPE, Request.CODEC, (request, context) -> {
         if (context.player() instanceof ServerPlayer player) {
            fire(player, request.left() ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
         }
      });
   }

   /** TaCZ 가 있을 때만 쓸 수 있다. */
   public static boolean available() {
      return TACZ;
   }

   public static boolean is(ItemStack stack) {
      return stack.is(RetroChrome.IMPLANTS.get(Retro.ARM_SHOTGUN));
   }

   public static boolean installed(LivingEntity entity, HumanoidArm side) {
      return ArmImplants.has(entity, side, Shotgun::is);
   }

   public static boolean installed(LivingEntity entity) {
      return ArmImplants.has(entity, Shotgun::is);
   }

   public static Barrel barrel(LivingEntity entity, HumanoidArm side) {
      return entity.hasData(STATE) ? entity.getData(STATE).get(side) : Barrel.EMPTY;
   }

   public static boolean out(LivingEntity entity, HumanoidArm side) {
      return barrel(entity, side).out() && installed(entity, side);
   }

   public static boolean out(LivingEntity entity) {
      return out(entity, HumanoidArm.RIGHT) || out(entity, HumanoidArm.LEFT);
   }

   public static int loadTicks() {
      return RetroConfig.ticks(RetroConfig.SHOTGUN_LOAD);
   }

   public static int interval() {
      return TACZ ? Tacz.interval() : 8;
   }

   private static void set(LivingEntity player, HumanoidArm side, Barrel barrel) {
      player.setData(STATE, player.getData(STATE).with(side, barrel));
   }

   private static boolean usable(LivingEntity player, HumanoidArm side) {
      return ArmHardware.fitted(player, side, RetroChrome.IMPLANTS.get(Retro.ARM_SHOTGUN)) && ArmHardware.free(player, side);
   }

   /** 원작 팔 전개 키가 부른다. */
   public static void deploy(LivingEntity player) {
      if (player.level().isClientSide() || !TACZ) {
         return;
      }
      boolean moved = false;
      for (HumanoidArm side : HumanoidArm.values()) {
         Barrel barrel = barrel(player, side);
         if (!barrel.out() && usable(player, side)) {
            set(player, side, new Barrel(true, barrel.shells(), -1000L, -1L));
            moved = true;
         }
      }
      if (moved) {
         player.level().playSound(null, player.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.4F, 1.5F);
         player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.4F, 1.2F);
      }
   }

   public static void retract(LivingEntity player, HumanoidArm side) {
      Barrel barrel = barrel(player, side);
      if (!player.level().isClientSide() && barrel.out()) {
         set(player, side, new Barrel(false, barrel.shells(), -1000L, -1L));
         player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.35F, 1.3F);
      }
   }

   private static void fire(ServerPlayer player, HumanoidArm side) {
      Barrel barrel = barrel(player, side);
      long now = player.level().getGameTime();
      if (!TACZ || !barrel.out() || barrel.loading() >= 0L || barrel.shells() <= 0 || now - barrel.fired() < Tacz.interval() - 1 || !player.isAlive() || player.isSpectator() || !usable(player, side)) {
         return;
      }
      if (!Tacz.shoot(player)) {
         return;
      }
      set(player, side, new Barrel(true, barrel.shells() - 1, now, -1L));
      Vec3 look = player.getLookAngle();
      Vec3 across = look.cross(new Vec3(0.0, 1.0, 0.0)).normalize().scale(side == HumanoidArm.RIGHT ? 0.35 : -0.35);
      Vec3 muzzle = player.getEyePosition().add(look.scale(1.1)).add(across).add(0.0, -0.3, 0.0);
      for (ServerPlayer near : player.serverLevel().players()) {
         player.serverLevel().sendParticles(near, ParticleTypes.SMOKE, false, muzzle.x, muzzle.y, muzzle.z, 5, 0.04, 0.04, 0.04, 0.03);
      }
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent.Post event) {
      if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasData(STATE)) {
         return;
      }
      long now = player.level().getGameTime();
      for (HumanoidArm side : HumanoidArm.values()) {
         Barrel barrel = barrel(player, side);
         if (!barrel.out()) {
            continue;
         }
         if (!TACZ || !player.isAlive() || !usable(player, side)) {
            retract(player, side);
         } else if (barrel.loading() >= 0L) {
            if (now - barrel.loading() >= loadTicks()) {
               int room = SHELLS - barrel.shells();
               int got = player.getAbilities().instabuild ? room : Tacz.take(player, room);
               set(player, side, new Barrel(true, barrel.shells() + Math.max(0, Math.min(room, got)), barrel.fired(), -1L));
               player.level().playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 0.5F, 1.4F);
            }
         } else if (barrel.shells() <= 0 && now - barrel.fired() >= 4L && (player.getAbilities().instabuild || now % 5L == 0L && Tacz.stocked(player))) {
            set(player, side, new Barrel(true, 0, barrel.fired(), now));
            player.level().playSound(null, player.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.4F, 1.7F);
         }
      }
   }
}
