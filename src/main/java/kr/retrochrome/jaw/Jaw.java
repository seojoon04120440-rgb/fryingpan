package kr.retrochrome.jaw;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.RetroConfig;
import kr.retrochrome.strider.Strides;
import kr.retrochrome.tail.Tail;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** 기계 턱. 배고프면 알아서 집어 먹고, 가까운 적을 물어 뜯는다. 질주와 꼬리의 상태는 읽기만 한다. */
@EventBusSubscriber(modid = RetroChrome.ID)
public final class Jaw {
   public static final int NONE = 0;
   public static final int EAT = 1;
   public static final int BITE = 2;
   public static final int CHEW_TICKS = 7;
   public static final int SNAP_TICKS = 4;
   private static final int STING_DELAY = 4;
   /** 턱이 스스로 먹지 않는 음식. 데이터팩으로 늘릴 수 있다. */
   public static final TagKey<Item> REFUSED = TagKey.create(Registries.ITEM, RetroChrome.id("jaw_refuses"));

   /** 모두에게 보이는 턱의 모습. */
   public record Look(long time, int action, ItemStack food, int target, int mood) {
      public static final Look NONE = new Look(0L, Jaw.NONE, ItemStack.EMPTY, -1, Hologram.IDLE);
      static final StreamCodec<RegistryFriendlyByteBuf, Look> CODEC = StreamCodec.composite(
         ByteBufCodecs.VAR_LONG, Look::time, ByteBufCodecs.VAR_INT, Look::action, ItemStack.OPTIONAL_STREAM_CODEC, Look::food,
         ByteBufCodecs.INT, Look::target, ByteBufCodecs.VAR_INT, Look::mood, Look::new
      );
   }

   public record Request(int target) implements CustomPacketPayload {
      public static final Type<Request> TYPE = new Type<>(RetroChrome.id("jaw_bite"));
      static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.composite(ByteBufCodecs.INT, Request::target, Request::new);

      @Override
      public Type<Request> type() {
         return TYPE;
      }
   }

   public record Draw(Hologram hologram) implements CustomPacketPayload {
      public static final Type<Draw> TYPE = new Type<>(RetroChrome.id("jaw_hologram"));
      static final StreamCodec<io.netty.buffer.ByteBuf, Draw> CODEC = Hologram.STREAM_CODEC.map(Draw::new, Draw::hologram);

      @Override
      public Type<Draw> type() {
         return TYPE;
      }
   }

   private static final class Session {
      long busy;
      long eat = -1L;
      long bite = -1L;
      long sting = -1L;
      long ready;
      long hurt = -100L;
      long fought = -100L;
      int target;
      ItemStack food = ItemStack.EMPTY;
   }

   private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, RetroChrome.ID);
   private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, RetroChrome.ID);
   public static final Supplier<AttachmentType<Look>> LOOK = TYPES.register("jaw_look", () -> AttachmentType.builder(() -> Look.NONE).sync(Look.CODEC).build());
   public static final Supplier<AttachmentType<Hologram>> HOLOGRAM = TYPES.register(
      "jaw_hologram", () -> AttachmentType.builder(() -> Hologram.DEFAULT).serialize(Hologram.CODEC).copyOnDeath().sync(Hologram.STREAM_CODEC).build()
   );
   /** 방어 파쇄. */
   public static final DeferredHolder<MobEffect, MobEffect> CRUSHED = EFFECTS.register(
      "crushed", () -> new JawEffect(0xD0662E)
         .addAttributeModifier(Attributes.ARMOR, RetroChrome.id("crushed"), -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
         .addAttributeModifier(Attributes.ARMOR_TOUGHNESS, RetroChrome.id("crushed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
   );
   /** 경직. */
   public static final DeferredHolder<MobEffect, MobEffect> STAGGERED = EFFECTS.register(
      "staggered", () -> new JawEffect(0xE8E2C8)
         .addAttributeModifier(Attributes.MOVEMENT_SPEED, RetroChrome.id("staggered"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
   );
   private static final Map<Player, Session> SESSIONS = new WeakHashMap<>();

   private Jaw() {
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
      registrar.playToServer(Draw.TYPE, Draw.CODEC, (draw, context) -> context.player().setData(HOLOGRAM, draw.hologram()));
   }

   public static void forget(Player player) {
      SESSIONS.remove(player);
   }

   public static Look look(Player player) {
      return player.hasData(LOOK) ? player.getData(LOOK) : Look.NONE;
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent.Post event) {
      if (!(event.getEntity() instanceof ServerPlayer player)) {
         return;
      }
      if (!player.isAlive() || player.isSpectator() || !Retro.HOLO_MANDIBLES.active(player)) {
         SESSIONS.remove(player);
         return;
      }
      Session session = SESSIONS.computeIfAbsent(player, key -> new Session());
      long now = player.level().getGameTime();
      if (session.bite >= 0L && now >= session.bite) {
         session.bite = -1L;
         snap(player, session, now);
      }
      if (session.sting >= 0L && now >= session.sting) {
         session.sting = -1L;
         sting(player, session);
      }
      if (session.eat >= 0L && now >= session.eat) {
         session.eat = -1L;
         swallow(player, session.food);
      }
      if (now % 10L == 0L && now >= session.busy && session.eat < 0L) {
         grab(player, session, now);
      }
      if (player.hurtTime > 0) {
         session.hurt = now;
      }
      if (now % 5L == 0L) {
         int mood = mood(player, session, now);
         Look look = look(player);
         if (look.mood() != mood) {
            player.setData(LOOK, new Look(look.time(), look.action(), look.food(), look.target(), mood));
         }
      }
   }

   private static int mood(ServerPlayer player, Session session, long now) {
      Look look = look(player);
      if (look.action() == EAT && now - look.time() < 18L) {
         return Hologram.EAT;
      }
      if (now - session.hurt < 20L || player.getHealth() <= player.getMaxHealth() * 0.3F) {
         return Hologram.HURT;
      }
      if (now - session.fought < 80L || player.getLastHurtMob() != null && player.tickCount - player.getLastHurtMobTimestamp() < 80) {
         return Hologram.FIGHT;
      }
      return player.getFoodData().getFoodLevel() <= 6 ? Hologram.HUNGRY : Hologram.IDLE;
   }

   private static void show(ServerPlayer player, Session session, long now, int action, ItemStack food, int target) {
      player.setData(LOOK, new Look(now, action, food, target, action == EAT ? Hologram.EAT : Hologram.FIGHT));
   }

   /** 사람 위장이라 날고기, 상한 음식, 탈이 나는 음식은 안 먹는다. 아껴 둘 만한 음식과 이름을 붙인 음식도 남겨 둔다. */
   public static boolean edible(Player player, ItemStack stack) {
      FoodProperties food = stack.isEmpty() ? null : stack.getFoodProperties(player);
      return food != null
         && food.nutrition() > 0
         && !food.canAlwaysEat()
         && !stack.is(REFUSED)
         && !stack.is(Tags.Items.FOODS_RAW_MEAT)
         && !stack.is(Tags.Items.FOODS_RAW_FISH)
         && !stack.is(Tags.Items.FOODS_FOOD_POISONING)
         && !stack.has(DataComponents.CUSTOM_NAME)
         && food.effects().stream().allMatch(effect -> effect.effect().getEffect().value().isBeneficial());
   }

   /** 넘치지 않게 먹을 수 있는 것 중 가장 든든한 음식. 많이 배고프면 조금 넘쳐도 먹는다. */
   private static ItemStack pick(ServerPlayer player) {
      int level = player.getFoodData().getFoodLevel();
      int room = 20 - level;
      ItemStack best = ItemStack.EMPTY;
      double most = -1.0E9;
      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         ItemStack stack = player.getInventory().getItem(i);
         if (!edible(player, stack)) {
            continue;
         }
         FoodProperties food = stack.getFoodProperties(player);
         boolean fits = food.nutrition() <= room;
         if (!fits && level > 6) {
            continue;
         }
         double score = fits ? food.nutrition() + food.saturation() * 0.1 : -food.nutrition();
         if (score > most) {
            most = score;
            best = stack;
         }
      }
      return best;
   }

   private static void grab(ServerPlayer player, Session session, long now) {
      if (player.getAbilities().instabuild || player.isUsingItem() || !player.getFoodData().needsFood()) {
         return;
      }
      ItemStack found = pick(player);
      if (found.isEmpty()) {
         return;
      }
      session.food = found.copyWithCount(1);
      session.eat = now + CHEW_TICKS;
      session.busy = now + RetroConfig.ticks(RetroConfig.JAW_EAT_SECONDS);
      show(player, session, now, EAT, session.food, -1);
      player.level().playSound(null, player.blockPosition(), SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.22F, 1.9F);
   }

   private static void swallow(ServerPlayer player, ItemStack wanted) {
      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         ItemStack stack = player.getInventory().getItem(i);
         if (ItemStack.isSameItemSameComponents(stack, wanted)) {
            ItemStack one = stack.copyWithCount(1);
            ItemStack rest = EventHooks.onItemUseFinish(player, one.copy(), 0, one.finishUsingItem(player.level(), player));
            stack.shrink(1);
            if (!rest.isEmpty()) {
               player.getInventory().placeItemBackInInventory(rest);
            }
            Vec3 mouth = player.getEyePosition().add(player.getViewVector(1.0F).scale(0.45)).add(0.0, -0.25, 0.0);
            player.serverLevel().sendParticles(new ItemParticleOption(ParticleTypes.ITEM, wanted), mouth.x, mouth.y, mouth.z, 9, 0.08, 0.05, 0.08, 0.05);
            player.level().playSound(null, player.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.45F, 1.6F);
            return;
         }
      }
   }

   private static boolean free(ServerPlayer player) {
      Strides.Mode mode = Strides.mode(player);
      return mode != Strides.Mode.LEAP && mode != Strides.Mode.POUNCE;
   }

   private static void serve(ServerPlayer player, int id) {
      Entity target = player.level().getEntity(id);
      if (target == null || player.isSpectator() || !Retro.HOLO_MANDIBLES.active(player) || !free(player) || !Strides.prey(player, target)
         || Tail.gap(player, target) > RetroConfig.get(RetroConfig.JAW_RANGE) + 1.0) {
         return;
      }
      long now = player.level().getGameTime();
      Session session = SESSIONS.computeIfAbsent(player, key -> new Session());
      if (now < session.ready) {
         return;
      }
      session.ready = now + RetroConfig.ticks(RetroConfig.JAW_COOLDOWN);
      session.bite = now + SNAP_TICKS;
      session.busy = Math.max(session.busy, now + 16L);
      session.eat = -1L;
      session.target = id;
      show(player, session, now, BITE, ItemStack.EMPTY, id);
      player.level().playSound(null, player.blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.35F, 1.7F);
   }

   private static void snap(ServerPlayer player, Session session, long now) {
      if (!(player.level().getEntity(session.target) instanceof LivingEntity target)
         || !target.isAlive()
         || Tail.gap(player, target) > RetroConfig.get(RetroConfig.JAW_RANGE) + 1.5) {
         return;
      }
      session.fought = now;
      if (target instanceof Player other && other.isBlocking()) {
         other.disableShield();
      }
      target.invulnerableTime = 0;
      if (target.hurt(player.damageSources().playerAttack(player), RetroConfig.get(RetroConfig.JAW_DAMAGE).floatValue())) {
         player.setLastHurtMob(target);
      }
      double y = target.getY(0.7);
      player.serverLevel().sendParticles(ParticleTypes.CRIT, target.getX(), y, target.getZ(), 12, 0.2, 0.15, 0.2, 0.4);
      player.level().playSound(null, target.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 0.7F, 1.5F);
      player.level().playSound(null, target.blockPosition(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.35F, 0.7F);
      if (!target.isAlive()) {
         return;
      }
      target.addEffect(new MobEffectInstance(CRUSHED, RetroConfig.ticks(RetroConfig.JAW_CRUSH_SECONDS), 0), player);
      if (!target.getType().is(Tags.EntityTypes.BOSSES) && target.getMaxHealth() <= RetroConfig.get(RetroConfig.TOPPLE_LIMIT)) {
         target.addEffect(new MobEffectInstance(STAGGERED, RetroConfig.ticks(RetroConfig.JAW_STAGGER_SECONDS), 0, false, false), player);
         target.setDeltaMovement(0.0, Math.min(0.0, target.getDeltaMovement().y), 0.0);
         target.hurtMarked = true;
         if (target instanceof Mob mob) {
            mob.getNavigation().stop();
         }
      }
      session.sting = now + STING_DELAY;
   }

   /** 물린 자리에 바로 독침. 꼬리가 원래 열어 둔 마무리 동작을 부를 뿐, 꼬리 쪽 상태는 건드리지 않는다. */
   private static void sting(ServerPlayer player, Session session) {
      if (player.level().getEntity(session.target) instanceof LivingEntity target
         && target.isAlive()
         && free(player)
         && Tail.gap(player, target) <= RetroConfig.get(RetroConfig.TAIL_RANGE) + 1.0) {
         Tail.finish(player, target);
      }
   }

   /** 경직된 상대는 때리지 못한다. */
   @SubscribeEvent
   public static void incoming(LivingIncomingDamageEvent event) {
      if (event.getSource().getDirectEntity() instanceof LivingEntity attacker
         && attacker != event.getEntity()
         && attacker == event.getSource().getEntity()
         && attacker.hasEffect(STAGGERED)) {
         event.setCanceled(true);
      }
   }
}
