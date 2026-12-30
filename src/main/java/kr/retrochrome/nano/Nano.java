package kr.retrochrome.nano;

import com.chromeware.cyberware.ArmHardware;
import com.chromeware.cyberware.ArmImplants;
import com.chromeware.sandevistan.Sandevistan;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.RetroConfig;
import kr.retrochrome.strider.Strides;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** 나노 코어: 한정된 알갱이를 칼날, 방어판, 흩어지기 대시가 나눠 쓴다. */
@EventBusSubscriber(modid = RetroChrome.ID)
public final class Nano {
   public static final int RIGHT = 0;
   public static final int LEFT = 1;
   public static final int GREAT = 2;
   public static final int FULL = 100;
   public static final int DASHES = 2;
   /** 클릭한 뒤 칼날이 닿을 때까지의 틱. */
   public static final int SLASH_LAND = 2;
   public static final int SLASH_INTERVAL = 8;
   public static final int GREAT_LAND = 3;
   public static final int GREAT_REST = 16;
   public static final int DASH_TICKS = 4;
   private static final int DASH_IMMUNE = 7;
   /** 칼날이 이만큼은 커져야 대검으로 내려친다. */
   public static final float LEAST = 0.35F;
   public static final int FRONT = 0;
   public static final int BACK = 1;
   public static final int LEFT_SIDE = 2;
   public static final int RIGHT_SIDE = 3;
   public static final int HEAD = 4;

   /** 시각은 모두 게임 시간. charge 가 음수면 대검을 모으는 중이 아니다. */
   public record State(
      boolean out, int grains, int dashes, long slash, int kind, long charge, float power, long hit, int part, long dash, float dashX, float dashZ, boolean over
   ) {
      public static final State EMPTY = new State(false, FULL, DASHES, -1000L, 0, -1L, 0.0F, -1000L, 0, -1000L, 0.0F, 0.0F, false);
      static final StreamCodec<FriendlyByteBuf, State> CODEC = StreamCodec.of(
         (buffer, state) -> {
            buffer.writeBoolean(state.out);
            buffer.writeByte(state.grains);
            buffer.writeByte(state.dashes);
            buffer.writeLong(state.slash);
            buffer.writeByte(state.kind);
            buffer.writeLong(state.charge);
            buffer.writeFloat(state.power);
            buffer.writeLong(state.hit);
            buffer.writeByte(state.part);
            buffer.writeLong(state.dash);
            buffer.writeFloat(state.dashX);
            buffer.writeFloat(state.dashZ);
            buffer.writeBoolean(state.over);
         },
         buffer -> new State(
            buffer.readBoolean(), buffer.readByte(), buffer.readByte(), buffer.readLong(), buffer.readByte(), buffer.readLong(), buffer.readFloat(),
            buffer.readLong(), buffer.readByte(), buffer.readLong(), buffer.readFloat(), buffer.readFloat(), buffer.readBoolean()
         )
      );

      State blade(boolean out, long charge) {
         return new State(out, this.grains, this.dashes, this.slash, this.kind, charge, this.power, this.hit, this.part, this.dash, this.dashX, this.dashZ, this.over);
      }

      State struck(long slash, int kind, float power) {
         return new State(this.out, this.grains, this.dashes, slash, kind, -1L, power, this.hit, this.part, this.dash, this.dashX, this.dashZ, this.over);
      }

      State stock(int grains, int dashes) {
         return new State(this.out, grains, dashes, this.slash, this.kind, this.charge, this.power, this.hit, this.part, this.dash, this.dashX, this.dashZ, this.over);
      }

      State guarded(long hit, int part) {
         return new State(this.out, this.grains, this.dashes, this.slash, this.kind, this.charge, this.power, hit, part, this.dash, this.dashX, this.dashZ, this.over);
      }

      State dashed(long dash, float x, float z) {
         return new State(this.out, this.grains, this.dashes, this.slash, this.kind, this.charge, this.power, this.hit, this.part, dash, x, z, this.over);
      }

      State covering(boolean over) {
         return new State(
            false, this.grains, this.dashes, this.slash, this.kind, -1L, this.power, this.hit, this.part, this.dash, this.dashX, this.dashZ, over
         );
      }
   }

   /** 베기, 대검 모으기 시작, 놓기. */
   public record Blade(int action) implements CustomPacketPayload {
      public static final int BEGIN = 2;
      public static final int RELEASE = 3;
      public static final Type<Blade> TYPE = new Type<>(RetroChrome.id("nano_blade"));
      static final StreamCodec<RegistryFriendlyByteBuf, Blade> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Blade::action, Blade::new);

      @Override
      public Type<Blade> type() {
         return TYPE;
      }
   }

   public record Dash(float x, float z) implements CustomPacketPayload {
      public static final Type<Dash> TYPE = new Type<>(RetroChrome.id("nano_dash"));
      static final StreamCodec<RegistryFriendlyByteBuf, Dash> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Dash::x, ByteBufCodecs.FLOAT, Dash::z, Dash::new);

      @Override
      public Type<Dash> type() {
         return TYPE;
      }
   }

   private static final class Session {
      float grains = FULL;
      long restUntil;
      final long[] ready = new long[2];
      long landAt = -1L;
      int landKind;
      float landPower;
      long cutUntil;
      long nextDash;
      long dashUntil = -1000L;
      Vec3 from;
      final Set<Integer> passed = new HashSet<>();
   }

   private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, RetroChrome.ID);
   public static final Supplier<AttachmentType<State>> STATE = TYPES.register(
      "nano", () -> AttachmentType.builder(() -> State.EMPTY).sync(State.CODEC).build()
   );
   private static final Map<Player, Session> SESSIONS = new WeakHashMap<>();

   private Nano() {
   }

   public static void register(IEventBus bus) {
      TYPES.register(bus);
   }

   public static void payloads(PayloadRegistrar registrar) {
      registrar.playToServer(Blade.TYPE, Blade.CODEC, (request, context) -> {
         if (context.player() instanceof ServerPlayer player) {
            serve(player, request.action());
         }
      });
      registrar.playToServer(Dash.TYPE, Dash.CODEC, (request, context) -> {
         if (context.player() instanceof ServerPlayer player) {
            dash(player, request.x(), request.z());
         }
      });
   }

   public static void forget(Player player) {
      SESSIONS.remove(player);
   }

   public static State state(LivingEntity entity) {
      return entity.hasData(STATE) ? entity.getData(STATE) : State.EMPTY;
   }

   public static boolean active(Player player) {
      return Retro.NANO_CORE.active(player);
   }

   private static Session session(Player player) {
      return SESSIONS.computeIfAbsent(player, key -> new Session());
   }

   private static boolean geared(LivingEntity player, HumanoidArm side) {
      return !ArmImplants.get(player, side).item().isEmpty();
   }

   /** 다른 팔 장비가 있는 팔에는, 나노로 덮기로 골랐을 때만 칼날이 난다. */
   public static boolean fits(LivingEntity player, HumanoidArm side) {
      return (state(player).over() || !geared(player, side)) && ArmHardware.free(player, side);
   }

   /** 칼날이 지금 이 팔의 장비를 덮고 있는가. */
   public static boolean covers(LivingEntity player, HumanoidArm side) {
      return state(player).over() && geared(player, side);
   }

   /** 팔 장비와 나노 칼날을 오갈 수 있는가. */
   public static boolean switchable(Player player) {
      return active(player) && (geared(player, HumanoidArm.RIGHT) || geared(player, HumanoidArm.LEFT));
   }

   /** 다음에 펼 것을 팔 장비와 나노 칼날 사이에서 바꾼다. */
   public static void swap(Player player) {
      boolean over = !state(player).over();
      player.setData(STATE, state(player).covering(over));
      player.displayClientMessage(Component.translatable(over ? "message.retrochrome.nano_blades" : "message.retrochrome.arm_gear"), true);
   }

   public static boolean deployable(Player player) {
      return active(player) && (fits(player, HumanoidArm.RIGHT) || fits(player, HumanoidArm.LEFT));
   }

   public static boolean out(LivingEntity entity) {
      return state(entity).out() && (fits(entity, HumanoidArm.RIGHT) || fits(entity, HumanoidArm.LEFT));
   }

   public static boolean out(LivingEntity entity, HumanoidArm side) {
      return state(entity).out() && fits(entity, side);
   }

   /** 대검이 되는 팔. */
   public static HumanoidArm main(LivingEntity entity) {
      return fits(entity, HumanoidArm.RIGHT) ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
   }

   public static float growth(float chargeTicks) {
      return Mth.clamp((chargeTicks - 2.0F) / RetroConfig.ticks(RetroConfig.NANO_CHARGE), 0.0F, 1.0F);
   }

   public static void deploy(LivingEntity entity) {
      if (!entity.level().isClientSide() && entity instanceof Player player && !state(player).out() && deployable(player)) {
         player.setData(STATE, state(player).blade(true, -1L));
         sound(player, SoundEvents.SAND_BREAK, 0.5F, 1.7F);
         sound(player, SoundEvents.CHAIN_PLACE, 0.5F, 1.6F);
         session(player).landAt = -1L;
      }
   }

   public static void retract(LivingEntity entity) {
      if (!entity.level().isClientSide() && state(entity).out()) {
         entity.setData(STATE, state(entity).blade(false, -1L));
         sound(entity, SoundEvents.SAND_FALL, 0.8F, 1.5F);
      }
   }

   private static void sound(Entity entity, SoundEvent sound, float volume, float pitch) {
      entity.level().playSound(null, entity.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch);
   }

   private static void spend(ServerPlayer player, Session session, float grains) {
      session.grains = Math.max(0.0F, session.grains - grains);
      session.restUntil = player.level().getGameTime() + 20L;
   }

   /** 알갱이가 줄면 칼날이 짧고 약해진다. */
   private static float strength(Session session) {
      return 0.5F + 0.5F * session.grains / FULL;
   }

   private static void serve(ServerPlayer player, int action) {
      State state = state(player);
      Session session = session(player);
      long now = player.level().getGameTime();
      if (!state.out() || !player.isAlive() || player.isSpectator() || !active(player)) {
         return;
      }
      if (action == RIGHT || action == LEFT) {
         HumanoidArm side = action == LEFT ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
         if (!fits(player, side) || now < session.ready[action] || state.charge() >= 0L) {
            return;
         }
         land(session);
         session.ready[action] = now + SLASH_INTERVAL - 1;
         session.ready[1 - action] = Math.max(session.ready[1 - action], now + 3L);
         session.landAt = now + SLASH_LAND;
         session.landKind = action;
         session.cutUntil = now + 6L;
         player.setData(STATE, state.struck(now, action, 0.0F));
         sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, 1.25F + player.getRandom().nextFloat() * 0.15F);
         sound(player, SoundEvents.TRIDENT_THROW.value(), 0.35F, 1.7F);
      } else if (action == Blade.BEGIN) {
         if (state.charge() < 0L && fits(player, main(player)) && session.landAt < 0L && now >= session.ready[RIGHT] - 6L) {
            player.setData(STATE, state.blade(true, now));
            sound(player, SoundEvents.SAND_PLACE, 0.8F, 0.7F);
         }
      } else if (action == Blade.RELEASE && state.charge() >= 0L) {
         float power = growth(now - state.charge());
         if (power < LEAST) {
            player.setData(STATE, state.blade(true, -1L));
            return;
         }
         session.landAt = now + GREAT_LAND;
         session.landKind = GREAT;
         session.landPower = power;
         session.cutUntil = now + 8L;
         session.ready[RIGHT] = session.ready[LEFT] = now + GREAT_REST;
         player.setData(STATE, state.struck(now, GREAT, power));
         sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.6F);
         sound(player, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.5F, 0.7F);
      }
   }

   /** 아직 닿지 않은 베기가 다음 베기에 밀려 사라지지 않게 한다. */
   private static void land(Session session) {
      session.landAt = Math.min(session.landAt, -1L);
   }

   private static void slash(ServerPlayer player, Session session) {
      Vec3 eye = player.getEyePosition();
      Vec3 look = player.getLookAngle();
      double reach = RetroConfig.get(RetroConfig.NANO_REACH) * (0.75 + 0.25 * session.grains / FULL);
      float damage = RetroConfig.get(RetroConfig.NANO_DAMAGE).floatValue() * strength(session);
      strike(player, session, damage, 0.25, reach, target -> {
         Vec3 to = target.getBoundingBox().getCenter().subtract(eye);
         double gap = nearest(eye, target).distanceTo(eye);
         double cosine = to.normalize().dot(look);
         return gap <= reach && (cosine > 0.5 || gap < 1.2 && cosine > 0.0) && (Strides.hostile(player, target) || cosine > 0.95);
      });
      spend(player, session, 2.0F);
   }

   private static void slam(ServerPlayer player, Session session) {
      float power = session.landPower;
      Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot());
      Vec3 from = player.position();
      double reach = RetroConfig.get(RetroConfig.NANO_REACH) + 3.0 * power;
      float damage = RetroConfig.get(RetroConfig.NANO_GREAT_DAMAGE).floatValue() * (0.4F + 0.6F * power) * strength(session);
      boolean full = power >= 1.0F;
      strike(player, session, damage, 0.6, reach, target -> {
         Vec3 to = target.position().subtract(from);
         double ahead = to.x * look.x + to.z * look.z;
         double aside = Math.abs(to.x * look.z - to.z * look.x) - target.getBbWidth() * 0.5;
         boolean inside = ahead > -0.6 && ahead - target.getBbWidth() * 0.5 < reach && aside < 1.1 + 0.5 * power && to.y < 3.2 && to.y + target.getBbHeight() > -2.5;
         if (inside && full && Strides.hostile(player, target)) {
            Strides.topple(player, target);
         }
         return inside && (Strides.hostile(player, target) || aside < 0.1);
      });
      spend(player, session, 26.0F * power);
      Vec3 tip = from.add(look.scale(reach * 0.75));
      sound(player, SoundEvents.MACE_SMASH_GROUND_HEAVY, 0.5F + 0.5F * power, 0.9F);
      sound(player, SoundEvents.ANVIL_LAND, 0.25F * power, 0.6F);
      for (int i = 1; i <= 6; i++) {
         Vec3 at = from.add(look.scale(reach * i / 6.0));
         BlockState block = player.level().getBlockState(BlockPos.containing(at.x, from.y - 0.2, at.z));
         if (!block.isAir()) {
            player.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block), at.x, from.y + 0.1, at.z, (int)(9 * power), 0.3, 0.05, 0.3, 0.15);
         }
      }
      player.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y + 0.6, tip.z, 1, 0.0, 0.0, 0.0, 0.0);
   }

   private static Vec3 nearest(Vec3 eye, Entity target) {
      return new Vec3(
         Mth.clamp(eye.x, target.getBoundingBox().minX, target.getBoundingBox().maxX),
         Mth.clamp(eye.y, target.getBoundingBox().minY, target.getBoundingBox().maxY),
         Mth.clamp(eye.z, target.getBoundingBox().minZ, target.getBoundingBox().maxZ)
      );
   }

   private static void strike(ServerPlayer player, Session session, float damage, double push, double reach, Predicate<LivingEntity> within) {
      Vec3 eye = player.getEyePosition();
      for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(reach + 1.0), entity -> Strides.prey(player, entity))) {
         if (entity instanceof LivingEntity target && within.test(target) && seen(player, eye, target)) {
            cut(player, session, target, damage, push);
         }
      }
   }

   private static boolean seen(ServerPlayer player, Vec3 eye, Entity target) {
      Vec3 middle = target.getBoundingBox().getCenter();
      return player.level().clip(new ClipContext(eye, middle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS
         || player.hasLineOfSight(target);
   }

   private static void cut(ServerPlayer player, Session session, LivingEntity target, float damage, double push) {
      target.invulnerableTime = 0;
      if (!target.hurt(player.damageSources().playerAttack(player), damage)) {
         return;
      }
      player.setLastHurtMob(target);
      target.knockback(push, player.getX() - target.getX(), player.getZ() - target.getZ());
      player.serverLevel().sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 7, 0.25, 0.25, 0.25, 0.3);
      sound(target, SoundEvents.TRIDENT_HIT, 0.5F, 1.35F);
      if (!target.isAlive()) {
         // 쓰러뜨린 상대에게서 알갱이를 되찾는다.
         session.grains = Math.min(FULL, session.grains + 20.0F);
         sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 0.8F);
      }
   }

   public static boolean canDash(Player player) {
      return active(player) && !player.isSpectator() && !player.isPassenger() && !player.isFallFlying() && !player.getAbilities().flying
         && !player.isSleeping() && !player.isInLava() && player.isAlive();
   }

   private static void dash(ServerPlayer player, float x, float z) {
      float length = Mth.sqrt(x * x + z * z);
      State state = state(player);
      Session session = session(player);
      long now = player.level().getGameTime();
      if (!(length > 1.0E-3F) || !Float.isFinite(length) || state.dashes() <= 0 || now - state.dash() < DASH_TICKS || !canDash(player)) {
         return;
      }
      // 산데비스탄이 켜져 있는 동안은 횟수가 줄지 않는다.
      if (!Sandevistan.isActive(player)) {
         if (state.dashes() == DASHES) {
            session.nextDash = now + RetroConfig.ticks(RetroConfig.NANO_DASH_COOLDOWN);
         }
         state = state.stock(state.grains(), state.dashes() - 1);
      }
      player.setData(STATE, state.dashed(now, x / length, z / length));
      session.dashUntil = now + DASH_IMMUNE;
      session.from = player.position();
      session.passed.clear();
      spend(player, session, 8.0F);
      player.fallDistance = 0.0F;
      player.causeFoodExhaustion(0.2F);
      sound(player, SoundEvents.SAND_BREAK, 0.9F, 1.3F);
      sound(player, SoundEvents.BREEZE_JUMP, 0.35F, 1.6F);
   }

   /** 흩어진 채 지나간 자리에 있던 적. 칼날을 펴고 있었다면 다시 뭉치는 순간 베인다. */
   private static void pass(ServerPlayer player, Session session, long now) {
      if (now <= session.dashUntil - 1L) {
         player.fallDistance = 0.0F;
         Vec3 to = player.position();
         if (session.from != null && to.distanceToSqr(session.from) < 144.0) {
            for (Entity entity : player.level().getEntities(player, player.getBoundingBox().expandTowards(session.from.subtract(to)).inflate(0.9, 0.3, 0.9),
               entity -> Strides.prey(player, entity) && Strides.hostile(player, entity))) {
               session.passed.add(entity.getId());
            }
         }
         session.from = to;
      } else if (now == session.dashUntil) {
         sound(player, SoundEvents.CHAIN_PLACE, 0.5F, 1.2F);
         if (out(player)) {
            for (int id : session.passed) {
               if (player.level().getEntity(id) instanceof LivingEntity target && Strides.prey(player, target)) {
                  cut(player, session, target, RetroConfig.get(RetroConfig.NANO_DAMAGE).floatValue() * 0.8F * strength(session), 0.0);
                  player.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY(0.5), target.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
               }
            }
         }
         session.passed.clear();
      }
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent.Post event) {
      if (!(event.getEntity() instanceof ServerPlayer player)) {
         return;
      }
      if (!active(player)) {
         if (player.hasData(STATE)) {
            retract(player);
            SESSIONS.remove(player);
            player.removeData(STATE);
         }
         return;
      }
      Session session = session(player);
      State state = state(player);
      long now = player.level().getGameTime();
      if (state.out() && (!player.isAlive() || !deployable(player))) {
         retract(player);
         state = state(player);
      }
      if (session.landAt >= 0L && now >= session.landAt) {
         session.landAt = -1L;
         if (state.out()) {
            if (session.landKind == GREAT) {
               slam(player, session);
            } else {
               slash(player, session);
            }
         }
      }
      if (state.charge() >= 0L && now - state.charge() == 2L + RetroConfig.ticks(RetroConfig.NANO_CHARGE)) {
         // 대검이 다 굳었다는 신호.
         sound(player, SoundEvents.ANVIL_PLACE, 0.45F, 1.6F);
         sound(player, SoundEvents.TRIDENT_RETURN, 0.8F, 0.6F);
      }
      pass(player, session, now);
      if (now >= session.restUntil && state.charge() < 0L) {
         session.grains = Math.min(FULL, session.grains + RetroConfig.get(RetroConfig.NANO_REGROWTH).floatValue() / 20.0F);
      }
      int dashes = state.dashes();
      if (dashes < DASHES && now >= session.nextDash) {
         dashes++;
         session.nextDash = now + RetroConfig.ticks(RetroConfig.NANO_DASH_COOLDOWN);
      }
      int grains = Math.round(session.grains);
      if (dashes != state.dashes() || Math.abs(grains - state.grains()) >= 4 || grains != state.grains() && (grains == FULL || grains == 0)) {
         player.setData(STATE, state(player).stock(grains, dashes));
      }
   }

   public static float grains(ServerPlayer player) {
      return session(player).grains;
   }

   private static boolean dashing(Player player, long now) {
      Session session = SESSIONS.get(player);
      return session != null && now <= session.dashUntil;
   }

   private static boolean parries(ServerPlayer player, Vec3 from) {
      Session session = SESSIONS.get(player);
      if (session == null || !out(player) || player.level().getGameTime() > session.cutUntil) {
         return false;
      }
      return from.subtract(player.getEyePosition()).normalize().dot(player.getLookAngle()) > 0.3;
   }

   private static void clang(ServerPlayer player) {
      Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(1.1)).add(0.0, -0.2, 0.0);
      player.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 12, 0.15, 0.15, 0.15, 0.35);
      player.serverLevel().sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.4);
      sound(player, SoundEvents.TRIDENT_HIT_GROUND, 0.9F, 1.8F);
      sound(player, SoundEvents.ANVIL_PLACE, 0.25F, 2.0F);
   }

   /** 베는 순간 앞에서 날아온 화살은 보는 쪽으로 튕겨 나간다. 흩어져 있을 때는 그대로 지나간다. */
   @SubscribeEvent
   public static void impact(ProjectileImpactEvent event) {
      if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof ServerPlayer player && event.getProjectile().getOwner() != player) {
         Projectile projectile = event.getProjectile();
         if (dashing(player, player.level().getGameTime())) {
            event.setCanceled(true);
         } else if (parries(player, projectile.position().subtract(projectile.getDeltaMovement())) && projectile.deflect(ProjectileDeflection.AIM_DEFLECT, player, player, true)) {
            event.setCanceled(true);
            clang(player);
         }
      }
   }

   @SubscribeEvent(priority = EventPriority.HIGH)
   public static void incoming(LivingIncomingDamageEvent event) {
      if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
         return;
      }
      Entity attacker = event.getSource().getEntity();
      if (attacker == null || attacker == player) {
         return;
      }
      if (dashing(player, player.level().getGameTime())) {
         event.setCanceled(true);
         return;
      }
      // 총알은 너무 빨라 날아오는 중에 잡을 수 없으므로 맞는 순간 쳐내고, 쏜 쪽이 되맞는다.
      if (event.getSource().getDirectEntity() instanceof Projectile && parries(player, attacker.getEyePosition())) {
         event.setCanceled(true);
         clang(player);
         if (attacker instanceof LivingEntity shooter && Strides.prey(player, shooter) && player.hasLineOfSight(shooter)) {
            shooter.hurt(player.damageSources().playerAttack(player), event.getAmount());
         }
      }
   }

   @SubscribeEvent(priority = EventPriority.LOW)
   public static void guard(LivingDamageEvent.Pre event) {
      if (!(event.getEntity() instanceof ServerPlayer player) || event.getNewDamage() <= 0.0F || !active(player)
         || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
         return;
      }
      Entity direct = event.getSource().getDirectEntity();
      Vec3 from = event.getSource().getSourcePosition();
      if (from == null) {
         return;
      }
      Session session = session(player);
      float block = event.getNewDamage() * RetroConfig.get(RetroConfig.NANO_GUARD).floatValue();
      float cost = RetroConfig.get(RetroConfig.NANO_GUARD_COST).floatValue();
      block = Math.min(block, session.grains / Math.max(0.01F, cost));
      if (block < 0.05F) {
         return;
      }
      event.setNewDamage(event.getNewDamage() - block);
      spend(player, session, block * cost);
      player.setData(STATE, state(player).guarded(player.level().getGameTime(), part(player, direct, from)));
      sound(player, SoundEvents.CHAIN_HIT, 0.9F, 0.8F);
      sound(player, SoundEvents.SAND_BREAK, 0.6F, 1.5F);
   }

   private static int part(ServerPlayer player, Entity direct, Vec3 from) {
      if (direct instanceof Projectile && direct.getY() > player.getEyeY() - 0.25) {
         return HEAD;
      }
      Vec3 to = from.subtract(player.position());
      double turn = Mth.wrapDegrees(Math.toDegrees(Math.atan2(-to.x, to.z)) - player.yBodyRot);
      return Math.abs(turn) < 50.0 ? FRONT : Math.abs(turn) > 130.0 ? BACK : turn > 0.0 ? RIGHT_SIDE : LEFT_SIDE;
   }
}
