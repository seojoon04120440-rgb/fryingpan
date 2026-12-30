package kr.retrochrome.nox;

import com.chromeware.netrunning.Netrunning;
import com.chromeware.netrunning.Quickhack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.RetroConfig;
import kr.retrochrome.strider.Strides;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.joml.Vector3f;

/** 블랙월 감염. 녹스에 맞을수록 붉은 노이즈가 쌓이고, 다 차면 먹혀서 옆의 적으로 번진다. */
@EventBusSubscriber(modid = RetroChrome.ID)
public final class Blackwall {
   public static final int FULL = 100;
   private static final int LINGER = 50;
   private static final int DELAY = 6;
   private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1.0F, 0.08F, 0.06F), 0.7F);

   /** amount 는 쌓인 노이즈(0~100), burst 는 마지막으로 먹힌 시각. */
   public record Noise(int amount, long burst) {
      public static final Noise NONE = new Noise(0, -1000L);
      static final StreamCodec<RegistryFriendlyByteBuf, Noise> CODEC = StreamCodec.composite(
         ByteBufCodecs.VAR_INT, Noise::amount, ByteBufCodecs.VAR_LONG, Noise::burst, Noise::new
      );
   }

   private static final class Infection {
      final LivingEntity host;
      Player source;
      float amount;
      long touched;

      Infection(LivingEntity host) {
         this.host = host;
      }
   }

   private record Leap(LivingEntity from, LivingEntity to, Player source, float amount, long at) {
   }

   private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, RetroChrome.ID);
   public static final Supplier<AttachmentType<Noise>> NOISE = TYPES.register("blackwall", () -> AttachmentType.builder(() -> Noise.NONE).sync(Noise.CODEC).build());
   private static final List<Infection> HOSTS = new ArrayList<>();
   private static final List<Leap> LEAPS = new ArrayList<>();

   private Blackwall() {
   }

   public static void register(IEventBus bus) {
      TYPES.register(bus);
   }

   public static Noise noise(LivingEntity entity) {
      return entity.hasData(NOISE) ? entity.getData(NOISE) : Noise.NONE;
   }

   private static float power(Player source) {
      return Netrunning.usable(source) ? RetroConfig.get(RetroConfig.NOX_DECK).floatValue() : 1.0F;
   }

   /** 녹스의 탄환 한 발. */
   static void hit(Player source, LivingEntity host, boolean head) {
      if (host.isAlive() && Strides.prey(source, host)) {
         infect(source, host, RetroConfig.get(RetroConfig.NOX_NOISE).floatValue() * (head ? 1.5F : 1.0F) * power(source));
      }
   }

   /** 녹스로 쓰러뜨리면 쌓여 있던 노이즈가 갈 곳을 찾는다. */
   static void killed(Player source, LivingEntity host) {
      float left = Math.max(35.0F, noise(host).amount() * 0.6F);
      remove(host);
      spread(source, host, left);
   }

   private static Infection find(LivingEntity host) {
      for (Infection infection : HOSTS) {
         if (infection.host == host) {
            return infection;
         }
      }
      return null;
   }

   private static void remove(LivingEntity host) {
      HOSTS.removeIf(infection -> infection.host == host);
   }

   private static void infect(Player source, LivingEntity host, float amount) {
      Infection infection = find(host);
      if (infection == null) {
         infection = new Infection(host);
         HOSTS.add(infection);
      }
      infection.source = source;
      infection.amount += amount;
      infection.touched = host.level().getGameTime();
      if (infection.amount >= FULL) {
         HOSTS.remove(infection);
         devour(source, host);
      } else {
         show(host, infection.amount, noise(host).burst());
      }
   }

   private static void show(LivingEntity host, float amount, long burst) {
      Noise now = new Noise((int)Math.ceil(amount), burst);
      Noise old = noise(host);
      boolean small = now.burst() == old.burst() && now.amount() > 0 && Math.abs(now.amount() - old.amount()) < 6;
      if (!small && !now.equals(old)) {
         host.setData(NOISE, now);
      }
   }

   private static void devour(Player source, LivingEntity host) {
      ServerLevel level = (ServerLevel)host.level();
      show(host, 0.0F, level.getGameTime());
      level.playSound(null, host.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.45F, 1.8F);
      level.playSound(null, host.blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 0.8F, 0.6F);
      level.sendParticles(RED, host.getX(), host.getY(0.5), host.getZ(), 40, host.getBbWidth() * 0.6, host.getBbHeight() * 0.35, host.getBbWidth() * 0.6, 0.0);
      float damage = Math.min(RetroConfig.get(RetroConfig.NOX_LIMIT).floatValue(), RetroConfig.get(RetroConfig.NOX_DAMAGE).floatValue() + host.getMaxHealth() * 0.35F);
      host.invulnerableTime = 0;
      host.hurt(level.damageSources().indirectMagic(source, source), damage);
      if (host.isAlive()) {
         host.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3, false, false), source);
      }
      spread(source, host, 45.0F);
   }

   private static void spread(Player source, LivingEntity from, float amount) {
      if (!(from.level() instanceof ServerLevel level)) {
         return;
      }
      // 블랙월 관문을 쓸 수 있는 넷러너라면 더 멀리, 더 많이 번진다.
      boolean gate = Netrunning.usable(source) && (Netrunning.builtIn(source, Quickhack.BLACKWALL_GATEWAY) || Netrunning.program(source, Quickhack.BLACKWALL_GATEWAY) != null);
      double range = gate ? 9.0 : 6.0;
      Vec3 middle = from.getBoundingBox().getCenter();
      Set<LivingEntity> taken = new HashSet<>();
      LEAPS.forEach(leap -> taken.add(leap.to()));
      level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(range), next -> next != from && !taken.contains(next)
            && Strides.prey(source, next) && Strides.hostile(source, next) && next.distanceToSqr(middle) < range * range && from.hasLineOfSight(next)).stream()
         .sorted(Comparator.comparingDouble(next -> next.distanceToSqr(middle))).limit(gate ? 5 : 3)
         .forEach(next -> LEAPS.add(new Leap(from, next, source, amount, level.getGameTime() + DELAY)));
   }

   private static void arc(ServerLevel level, LivingEntity from, LivingEntity to) {
      Vec3 a = from.getBoundingBox().getCenter();
      Vec3 b = to.getBoundingBox().getCenter();
      Vec3 last = a;
      for (int i = 1; i <= 5; i++) {
         Vec3 next = i == 5 ? b : a.lerp(b, i / 5.0).add((level.random.nextDouble() - 0.5) * 0.9, (level.random.nextDouble() - 0.5) * 0.9, (level.random.nextDouble() - 0.5) * 0.9);
         for (int k = 0; k < 7; k++) {
            Vec3 at = last.lerp(next, k / 7.0);
            level.sendParticles(RED, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
         }
         last = next;
      }
      level.sendParticles(ParticleTypes.CRIMSON_SPORE, b.x, b.y, b.z, 12, 0.3, 0.5, 0.3, 0.0);
      level.playSound(null, to.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.7F, 0.5F);
   }

   @SubscribeEvent
   public static void tick(ServerTickEvent.Post event) {
      if (!LEAPS.isEmpty()) {
         List<Leap> due = new ArrayList<>();
         LEAPS.removeIf(leap -> leap.to().level().getGameTime() >= leap.at() && due.add(leap));
         for (Leap leap : due) {
            if (leap.to().isAlive() && !leap.to().isRemoved() && leap.to().level() == leap.from().level() && leap.to().level() instanceof ServerLevel level) {
               arc(level, leap.from(), leap.to());
               infect(leap.source(), leap.to(), leap.amount());
            }
         }
      }
      Iterator<Infection> hosts = HOSTS.iterator();
      while (hosts.hasNext()) {
         Infection infection = hosts.next();
         LivingEntity host = infection.host;
         if (host.isRemoved() || !host.isAlive()) {
            hosts.remove();
            continue;
         }
         if (host.level().getGameTime() - infection.touched > LINGER) {
            infection.amount -= 2.0F;
            if (infection.amount <= 0.0F) {
               hosts.remove();
               show(host, 0.0F, noise(host).burst());
            } else {
               show(host, infection.amount, noise(host).burst());
            }
         }
      }
   }

   @SubscribeEvent
   public static void stop(ServerStoppedEvent event) {
      HOSTS.clear();
      LEAPS.clear();
   }
}
