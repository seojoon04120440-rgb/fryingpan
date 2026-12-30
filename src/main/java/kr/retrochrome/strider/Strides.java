package kr.retrochrome.strider;

import com.chromeware.cyberware.ArmImplants;
import com.chromeware.cyberware.CyberwareItems;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.RetroConfig;
import kr.retrochrome.tail.Tail;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** 만티드 스트라이더의 상태와 서버 쪽 규칙. 움직임 자체는 본인 화면(StrideControl)이 계산한다. */
@EventBusSubscriber(modid = RetroChrome.ID)
public final class Strides {
   public enum Mode {
      NONE, GALLOP, WALL, LEAP, POUNCE;

      static Mode of(int index) {
         return index >= 0 && index < values().length ? values()[index] : NONE;
      }
   }

   /** 모두에게 보이는 상태. wall 은 벽이 있는 쪽(없으면 -1), target 은 덮치는 상대. */
   public record State(Mode mode, int wall, int target) {
      public static final State NONE = new State(Mode.NONE, -1, -1);
      public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.composite(
         ByteBufCodecs.VAR_INT.map(Mode::of, Mode::ordinal), State::mode, ByteBufCodecs.INT, State::wall, ByteBufCodecs.INT, State::target, State::new
      );
   }

   public record Request(State state) implements CustomPacketPayload {
      public static final Type<Request> TYPE = new Type<>(RetroChrome.id("stride"));
      public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = State.CODEC.map(Request::new, Request::state);

      @Override
      public Type<Request> type() {
         return TYPE;
      }
   }

   private static final class Session {
      int ticks;
      int gallop;
      int landing;
      int slashes = -1;
      long pounceReady;
   }

   public static final int SLASHES = 4;
   public static final int SLASH_INTERVAL = 3;
   private static final int TOPPLE_TICKS = 30;
   private static final double CONTACT = 2.0;
   private static final ResourceLocation SPEED = RetroChrome.id("stride_speed");
   private static final ResourceLocation STEP = RetroChrome.id("stride_step");
   private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, RetroChrome.ID);
   public static final Supplier<AttachmentType<State>> STATE = TYPES.register(
      "stride", () -> AttachmentType.builder(() -> State.NONE).sync(State.CODEC).build()
   );
   /** 넘어진 상대가 일어나는 시각(게임 시간). */
   public static final Supplier<AttachmentType<Long>> TOPPLED = TYPES.register(
      "toppled", () -> AttachmentType.builder(() -> 0L).sync(ByteBufCodecs.VAR_LONG).build()
   );
   private static final Map<Player, Session> SESSIONS = new WeakHashMap<>();
   /** 내 화면의 나는 서버 답을 기다리지 않고 바로 움직인다. 클라이언트에서만 채워진다. */
   public static Function<Player, State> local = player -> null;

   private Strides() {
   }

   public static void register(IEventBus bus) {
      TYPES.register(bus);
   }

   public static void payloads(PayloadRegistrar registrar) {
      registrar.playToServer(Request.TYPE, Request.CODEC, (request, context) -> {
         if (context.player() instanceof ServerPlayer player) {
            serve(player, request.state());
         }
      });
   }

   public static void forget(Player player) {
      SESSIONS.remove(player);
   }

   public static State state(Player player) {
      if (player.level().isClientSide()) {
         State own = local.apply(player);
         if (own != null) {
            return own;
         }
      }
      return player.hasData(STATE) ? player.getData(STATE) : State.NONE;
   }

   public static Mode mode(Player player) {
      return state(player).mode();
   }

   public static boolean able(Player player) {
      return player.isAlive()
         && !player.isSpectator()
         && !player.getAbilities().flying
         && !player.isFallFlying()
         && !player.isPassenger()
         && !player.isSleeping()
         && !player.isInWater()
         && !player.isInLava()
         && Retro.MANTID_STRIDERS.active(player);
   }

   public static boolean toppled(Entity entity) {
      return entity.hasData(TOPPLED) && entity.getData(TOPPLED) > entity.level().getGameTime();
   }

   /** 덮쳐도 되는 상대. 주민, 길들인 동물, 갑옷 거치대는 건드리지 않는다. */
   public static boolean prey(Player player, Entity entity) {
      return entity instanceof LivingEntity living
         && living != player
         && living.isAlive()
         && living.isAttackable()
         && !living.isInvulnerable()
         && !(living instanceof ArmorStand)
         && !(living instanceof AbstractVillager)
         && !(living instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
         && !living.isAlliedTo(player)
         && !living.hasPassenger(player)
         && (!(living instanceof Player other) || !other.isSpectator() && !other.isCreative() && player.canHarmPlayer(other));
   }

   /** 똑바로 조준하지 않아도 골라도 되는 상대. 가축이나 화나지 않은 중립 몹, 다른 플레이어는 직접 조준해야 한다. */
   public static boolean hostile(Player player, Entity entity) {
      if (entity instanceof Player) {
         // 옆에서 같이 싸우는 친구가 휘말리지 않게, 방금 직접 때린 상대만 적으로 본다.
         return entity == player.getLastHurtMob() && player.tickCount - player.getLastHurtMobTimestamp() < 200;
      }
      return entity instanceof Enemy && !(entity instanceof NeutralMob) || entity == player.getLastHurtMob();
   }

   private static void serve(ServerPlayer player, State wanted) {
      Session session = SESSIONS.computeIfAbsent(player, key -> new Session());
      State now = state(player);
      if (wanted.mode() != Mode.NONE && !able(player)) {
         set(player, State.NONE);
         return;
      }
      if (wanted.mode() == Mode.POUNCE) {
         Entity target = player.level().getEntity(wanted.target());
         if (target == null
            || !prey(player, target)
            || now.mode() != Mode.LEAP && now.mode() != Mode.WALL
            || player.level().getGameTime() < session.pounceReady
            || player.distanceToSqr(target) > Math.pow(RetroConfig.get(RetroConfig.POUNCE_RANGE) + 4.0, 2.0)) {
            return;
         }
         session.slashes = -1;
         session.pounceReady = player.level().getGameTime() + RetroConfig.ticks(RetroConfig.POUNCE_COOLDOWN);
         player.level().playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.45F, 1.7F);
      } else if (wanted.mode() == Mode.LEAP && now.mode() != Mode.LEAP && now.mode() != Mode.POUNCE) {
         player.causeFoodExhaustion(0.2F);
         player.level().playSound(null, player.blockPosition(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 0.4F, 0.9F);
      } else if (wanted.mode() == Mode.GALLOP && now.mode() == Mode.NONE) {
         player.level().playSound(null, player.blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.35F, 1.8F);
      }
      set(player, wanted);
   }

   private static void set(ServerPlayer player, State next) {
      Session session = SESSIONS.computeIfAbsent(player, key -> new Session());
      State old = state(player);
      if (!old.equals(next)) {
         session.ticks = 0;
         if (next.mode() == Mode.NONE) {
            session.landing = 10;
         }
         player.setData(STATE, next);
         if (old.mode() == Mode.NONE != (next.mode() == Mode.NONE)) {
            player.refreshDimensions();
         }
      }
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent.Post event) {
      if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasData(STATE)) {
         return;
      }
      Session session = SESSIONS.computeIfAbsent(player, key -> new Session());
      State state = state(player);
      session.ticks++;
      session.landing = Math.max(0, session.landing - 1);
      if (state.mode() == Mode.NONE) {
         session.gallop = Math.max(0, session.gallop - 3);
      } else {
         if (!able(player)
            || state.mode() == Mode.WALL && session.ticks > RetroConfig.ticks(RetroConfig.WALL_SECONDS) + 20
            || state.mode() == Mode.POUNCE && session.ticks > 45) {
            set(player, State.NONE);
         }
         player.fallDistance = 0.0F;
         session.gallop++;
      }
      if (state.mode() == Mode.POUNCE) {
         pounce(player, session, state);
      }
      if (session.ticks % 4 == 0 || session.ticks == 1) {
         boosts(player, session);
      }
   }

   private static void boosts(ServerPlayer player, Session session) {
      boolean on = mode(player) != Mode.NONE;
      double ramp = Math.min(1.0, session.gallop / 60.0);
      double base = RetroConfig.get(RetroConfig.GALLOP_START);
      modify(player.getAttribute(Attributes.MOVEMENT_SPEED), SPEED,
         on ? base + (RetroConfig.get(RetroConfig.GALLOP_MAX) - base) * ramp : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
      modify(player.getAttribute(Attributes.STEP_HEIGHT), STEP, on ? 0.65 : 0.0, AttributeModifier.Operation.ADD_VALUE);
   }

   private static void modify(AttributeInstance attribute, ResourceLocation id, double amount, AttributeModifier.Operation operation) {
      if (attribute == null) {
         return;
      }
      if (amount == 0.0) {
         attribute.removeModifier(id);
      } else {
         AttributeModifier old = attribute.getModifier(id);
         if (old == null || Math.abs(old.amount() - amount) > 1.0E-4) {
            attribute.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
         }
      }
   }

   private static void pounce(ServerPlayer player, Session session, State state) {
      if (!(player.level().getEntity(state.target()) instanceof LivingEntity target) || !target.isAlive()) {
         return;
      }
      double reach = target.getBoundingBox().distanceToSqr(player.position().add(0.0, 0.7, 0.0));
      boolean blades = ArmImplants.has(player, stack -> stack.is(CyberwareItems.MANTIS_BLADES));
      if (session.slashes < 0) {
         if (reach <= CONTACT * CONTACT) {
            session.slashes = 0;
            session.ticks = 0;
            topple(player, target);
            cut(player, target, RetroConfig.get(RetroConfig.POUNCE_DAMAGE) + (blades ? RetroConfig.get(RetroConfig.BLADE_BONUS) : 0.0), 0);
         }
      } else if (session.slashes < SLASHES && session.ticks % SLASH_INTERVAL == 0 && reach <= 16.0) {
         session.slashes++;
         cut(player, target, RetroConfig.get(RetroConfig.SLASH_DAMAGE) * (blades ? 1.5 : 1.0), session.slashes);
         if (session.slashes == SLASHES - 1) {
            Tail.finish(player, target);
         }
      }
   }

   private static void cut(ServerPlayer player, LivingEntity target, double damage, int index) {
      target.invulnerableTime = 0;
      if (target.hurt(player.damageSources().playerAttack(player), (float)damage)) {
         player.setLastHurtMob(target);
      }
      double y = target.getY(0.35 + 0.12 * (index % 3));
      player.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), y, target.getZ(), 1, 0.15, 0.1, 0.15, 0.0);
      player.serverLevel().sendParticles(ParticleTypes.CRIT, target.getX(), y, target.getZ(), 8, 0.25, 0.2, 0.25, 0.35);
      player.level().playSound(null, target.blockPosition(),
         index == 0 ? SoundEvents.TRIDENT_HIT : SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, index == 0 ? 0.8F : 1.3F + 0.1F * index);
   }

   public static void topple(ServerPlayer player, LivingEntity target) {
      if (target.getType().is(Tags.EntityTypes.BOSSES) || target.getMaxHealth() > RetroConfig.get(RetroConfig.TOPPLE_LIMIT) || target.getBbHeight() > 3.2F) {
         return;
      }
      target.setData(TOPPLED, target.level().getGameTime() + TOPPLE_TICKS);
      target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, TOPPLE_TICKS, 6, false, false), player);
      if (target instanceof Mob mob) {
         mob.getNavigation().stop();
      }
   }

   @SubscribeEvent
   public static void incoming(LivingIncomingDamageEvent event) {
      Entity attacker = event.getSource().getDirectEntity();
      if (attacker != null && attacker != event.getEntity() && attacker == event.getSource().getEntity() && !attacker.level().isClientSide() && toppled(attacker)) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void fall(LivingFallEvent event) {
      if (event.getEntity() instanceof Player player) {
         Session session = player.level().isClientSide() ? null : SESSIONS.get(player);
         if (mode(player) != Mode.NONE || session != null && session.landing > 0) {
            event.setCanceled(true);
         }
      }
   }

   public static List<Direction> sides() {
      return List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
   }
}
