package kr.retrochrome.client.strider;

import com.chromeware.client.netrunning.Scanner;
import com.chromeware.compat.guns.GunCyberware;
import com.chromeware.mantis.MantisImplant;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.RetroConfig;
import kr.retrochrome.client.nano.NanoControl;
import kr.retrochrome.client.shotgun.ShotgunControl;
import kr.retrochrome.nano.Nano;
import kr.retrochrome.shotgun.Shotgun;
import kr.retrochrome.strider.Strides;
import net.minecraft.world.entity.HumanoidArm;
import kr.retrochrome.strider.Strides.Mode;
import kr.retrochrome.strider.Strides.State;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** 내 캐릭터의 네 발 질주, 벽 타기, 도약, 덮치기 움직임. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class StrideControl {
   private static final double PROBE = 0.12;
   private static State state = State.NONE;
   private static LocalPlayer owner;
   private static int run;
   private static int ticks;
   private static int lost;
   private static int air;
   private static int wallUsed;
   private static int latched = -1;
   private static boolean jumpHeld;
   /** 도약 중에 공격을 눌러 두면, 상대가 닿을 거리에 들어왔을 때 덮친다. */
   private static boolean hunting;
   /** 천장에 막혔거나 벽 타기 시간이 끝났으면, 벽에서 떨어질 때까지 다시 오르지 않는다. */
   private static boolean spent;
   private static int clear;
   private static int pounceReady;

   private StrideControl() {
   }

   public static State state() {
      return state;
   }

   public static State of(Entity entity) {
      return entity == owner && entity == Minecraft.getInstance().player ? state : null;
   }

   private static void set(LocalPlayer player, Mode mode, int wall, int target) {
      State next = new State(mode, wall, target);
      if (!next.equals(state)) {
         boolean resize = state.mode() == Mode.NONE != (mode == Mode.NONE);
         if (mode != state.mode()) {
            ticks = 0;
            lost = 0;
            air = 0;
            latched = -1;
            hunting = false;
         }
         state = next;
         if (mode == Mode.NONE) {
            run = 0;
         }
         if (resize) {
            player.refreshDimensions();
         }
         PacketDistributor.sendToServer(new Strides.Request(next));
      }
   }

   private static void set(LocalPlayer player, Mode mode) {
      set(player, mode, -1, -1);
   }

   @SubscribeEvent
   public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
      state = State.NONE;
      owner = null;
      run = 0;
   }

   @SubscribeEvent
   public static void tick(ClientTickEvent.Post event) {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (player == null || minecraft.isPaused()) {
         return;
      }
      if (owner != player) {
         owner = player;
         state = State.NONE;
         run = 0;
         spent = false;
         pounceReady = 0;
         // 차원을 옮기면 화면 쪽 플레이어가 새로 생기므로 서버에 남은 질주 상태도 지운다.
         PacketDistributor.sendToServer(new Strides.Request(state));
      }
      ticks++;
      boolean jump = player.input.jumping;
      boolean jumped = jump && !jumpHeld;
      jumpHeld = jump;
      if (!Strides.able(player)) {
         run = 0;
         set(player, Mode.NONE);
         return;
      }
      // 블레이드를 펴면 우클릭은 왼팔 칼날이라, 도약 중에는 일어서지 않고 덮치기로 쓴다.
      boolean airborne = state.mode() == Mode.LEAP || state.mode() == Mode.WALL || state.mode() == Mode.POUNCE;
      // 샷건이나 나노 칼날을 편 팔의 클릭은 그 무기의 것이라서, 질주와 도약을 끊지 않는다.
      boolean use = minecraft.screen == null && minecraft.options.keyUse.isDown() && !Shotgun.out(player, HumanoidArm.LEFT) && !Nano.out(player, HumanoidArm.LEFT) && !(airborne && MantisImplant.deployed(player)) || player.isUsingItem() || GunCyberware.aiming(player);
      // 맨티스 블레이드를 편 팔의 클릭은 달리기를 끊지 않는다. 달리면서 베고, 원작 칼날이 그 클릭을 처리한다.
      boolean blades = minecraft.screen == null && (minecraft.options.keyAttack.isDown() && MantisImplant.deployed(player, HumanoidArm.RIGHT) || minecraft.options.keyUse.isDown() && MantisImplant.deployed(player, HumanoidArm.LEFT));
      boolean hands = use && !blades || minecraft.screen == null && minecraft.options.keyAttack.isDown() && !Shotgun.out(player, HumanoidArm.RIGHT) && !Nano.out(player, HumanoidArm.RIGHT) && !MantisImplant.deployed(player, HumanoidArm.RIGHT);
      boolean forward = player.input.forwardImpulse > 0.1F;
      if (player.onGround()) {
         wallUsed = 0;
      }
      clear = player.onGround() && !player.horizontalCollision ? clear + 1 : 0;
      if (clear > 3) {
         spent = false;
      }
      switch (state.mode()) {
         case NONE -> stand(player, forward, hands);
         case GALLOP -> gallop(player, forward, hands);
         case WALL -> wall(player, forward, use, jumped);
         case LEAP -> leap(player, forward, use);
         case POUNCE -> pounce(player);
      }
   }

   private static void stand(LocalPlayer player, boolean forward, boolean hands) {
      if (hands || player.isShiftKeyDown() || !forward || !player.isSprinting()) {
         run = 0;
      } else if (++run >= RetroConfig.ticks(RetroConfig.GALLOP_WARMUP) && player.onGround()) {
         set(player, Mode.GALLOP);
      }
   }

   private static void gallop(LocalPlayer player, boolean forward, boolean hands) {
      if (hands || player.isShiftKeyDown()) {
         set(player, Mode.NONE);
         return;
      }
      if (forward && player.horizontalCollision && climb(player)) {
         return;
      }
      if (!forward || !player.isSprinting()) {
         if (++lost > 4) {
            set(player, Mode.NONE);
            return;
         }
         if (forward && player.getFoodData().getFoodLevel() > 6) {
            player.setSprinting(true);
         }
      } else {
         lost = 0;
      }
      air = player.onGround() ? 0 : air + 1;
      if (air > 5) {
         set(player, Mode.LEAP);
      }
   }

   /** 점프는 원작 게임이 이미 처리한 뒤에 불린다. 질주 중이었다면 긴 도약으로 바꾼다. */
   @SubscribeEvent(priority = EventPriority.LOWEST)
   public static void jumped(LivingEvent.LivingJumpEvent event) {
      if (event.getEntity() == owner && owner != null && state.mode() == Mode.GALLOP) {
         launch(owner, heading(owner), RetroConfig.get(RetroConfig.LEAP_SPEED), 0.52);
      }
   }

   private static void launch(LocalPlayer player, Vec3 direction, double speed, double lift) {
      double up = Mth.clamp(-player.getXRot() / 90.0F, -0.1F, 1.0F) * 0.45;
      player.setDeltaMovement(direction.x * speed, lift + Math.max(0.0, up), direction.z * speed);
      player.hasImpulse = true;
      jumpHeld = true;
      set(player, Mode.LEAP);
      ticks = 0;
   }

   private static void leap(LocalPlayer player, boolean forward, boolean use) {
      player.fallDistance = 0.0F;
      Entity target = hunting && !use ? choose(player) : null;
      if (target != null) {
         strike(player, target);
      } else if (use) {
         set(player, Mode.NONE);
      } else if (ticks > 2 && player.onGround()) {
         if (forward) {
            player.setSprinting(true);
            set(player, Mode.GALLOP);
         } else {
            set(player, Mode.NONE);
         }
      } else if (ticks > 3 && forward && player.horizontalCollision) {
         climb(player);
      }
   }

   private static boolean climb(LocalPlayer player) {
      // 머리 위가 3블록보다 낮은 곳(집 안, 굴)에서는 벽을 타지 않는다.
      if (spent || wallUsed >= RetroConfig.ticks(RetroConfig.WALL_SECONDS)
         || !player.level().noCollision(player, player.getBoundingBox().deflate(0.02, 0.0, 0.02).expandTowards(0.0, 1.6, 0.0))) {
         return false;
      }
      Vec3 look = heading(player);
      Direction best = null;
      double most = 0.35;
      for (Direction side : Strides.sides()) {
         double facing = look.x * side.getStepX() + look.z * side.getStepZ();
         if (facing > most && touching(player, side, 0.0) && touching(player, side, 1.3)) {
            most = facing;
            best = side;
         }
      }
      if (best == null) {
         return false;
      }
      set(player, Mode.WALL, best.get2DDataValue(), -1);
      return true;
   }

   /** 발 높이에서 lift 만큼 위로, side 쪽에 벽이 붙어 있는지. */
   private static boolean touching(LocalPlayer player, Direction side, double lift) {
      AABB box = player.getBoundingBox();
      AABB slice = new AABB(box.minX, box.minY + lift, box.minZ, box.maxX, box.minY + lift + 0.4, box.maxZ).deflate(0.02, 0.0, 0.02);
      return !player.level().noCollision(player, slice.move(side.getStepX() * PROBE, 0.0, side.getStepZ() * PROBE));
   }

   private static void wall(LocalPlayer player, boolean forward, boolean use, boolean jumped) {
      Direction side = Direction.from2DDataValue(state.wall());
      Vec3 into = new Vec3(side.getStepX(), 0.0, side.getStepZ());
      Vec3 look = heading(player);
      player.fallDistance = 0.0F;
      wallUsed++;
      if (jumped) {
         double facing = look.dot(into);
         Vec3 away = facing > -0.1 ? look.subtract(into.scale(facing)).scale(0.6).subtract(into) : look;
         launch(player, away.normalize(), RetroConfig.get(RetroConfig.LEAP_SPEED) * 0.8, 0.5);
         return;
      }
      boolean ceiling = player.verticalCollision && !player.verticalCollisionBelow && look.dot(into) > 0.6;
      if (ceiling || wallUsed > RetroConfig.ticks(RetroConfig.WALL_SECONDS)) {
         spent = true;
      }
      if (use || ceiling || !forward || player.isShiftKeyDown() || wallUsed > RetroConfig.ticks(RetroConfig.WALL_SECONDS)) {
         player.setDeltaMovement(into.scale(-0.12));
         set(player, use ? Mode.NONE : Mode.LEAP);
         return;
      }
      if (!touching(player, side, 0.0)) {
         player.setDeltaMovement(into.x * 0.42, 0.36, into.z * 0.42);
         set(player, Mode.LEAP);
         return;
      }
      // 보는 방향이 벽과 나란할수록 옆으로, 벽을 똑바로 볼수록 위로 달린다.
      Vec3 along = look.subtract(into.scale(look.dot(into)));
      double sideways = Math.min(1.0, along.length());
      double rise = Math.sqrt(1.0 - sideways * sideways * 0.92);
      double fade = 1.0 - 0.45 * wallUsed / Math.max(1.0, RetroConfig.ticks(RetroConfig.WALL_SECONDS));
      double speed = RetroConfig.get(RetroConfig.WALL_SPEED) * fade;
      boolean top = !touching(player, side, 1.0);
      player.setDeltaMovement(
         along.x * speed + into.x * 0.08, top ? Math.max(0.42, rise * speed) : rise * speed + 0.04, along.z * speed + into.z * 0.08
      );
      player.setSprinting(true);
      player.hasImpulse = true;
   }

   private static Vec3 heading(LocalPlayer player) {
      Vec2 input = player.input.getMoveVector();
      double yaw = Math.toRadians(player.getYRot());
      double left = input.x;
      double ahead = input.y;
      if (left * left + ahead * ahead < 0.01) {
         ahead = 1.0;
         left = 0.0;
      }
      return new Vec3(left * Math.cos(yaw) - ahead * Math.sin(yaw), 0.0, ahead * Math.cos(yaw) + left * Math.sin(yaw)).normalize();
   }

   /** 맨티스 블레이드를 펴면 원작이 클릭을 가져가므로, 도약 중에는 그보다 먼저 받는다. */
   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public static void click(InputEvent.InteractionKeyMappingTriggered event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || player != owner || Scanner.active() || ShotgunControl.owns(player, event) || NanoControl.owns(player, event)
         || !event.isAttack() && !(event.isUseItem() && MantisImplant.deployed(player))) {
         return;
      }
      if (state.mode() == Mode.POUNCE) {
         event.setCanceled(true);
         event.setSwingHand(false);
      } else if (state.mode() == Mode.LEAP || state.mode() == Mode.WALL) {
         Entity target = choose(player);
         if (target != null) {
            strike(player, target);
         } else {
            hunting = state.mode() == Mode.LEAP;
         }
         event.setCanceled(true);
         event.setSwingHand(false);
      }
   }

   public static void strike(LocalPlayer player, Entity target) {
      pounceReady = player.tickCount + RetroConfig.ticks(RetroConfig.POUNCE_COOLDOWN) + 2;
      set(player, Mode.POUNCE, -1, target.getId());
   }

   /** 조준점에 가장 가까운 상대. */
   public static Entity choose(LocalPlayer player) {
      if (player.tickCount < pounceReady) {
         return null;
      }
      double range = RetroConfig.get(RetroConfig.POUNCE_RANGE);
      Vec3 eye = player.getEyePosition();
      Vec3 look = player.getViewVector(1.0F);
      Entity best = null;
      double least = Double.MAX_VALUE;
      for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(range), entity -> Strides.prey(player, entity))) {
         Vec3 to = entity.getBoundingBox().getCenter().subtract(eye);
         double distance = to.length();
         double cosine = to.dot(look) / Math.max(1.0E-4, distance);
         if (distance > range || cosine < 0.7 && distance > 2.5 || cosine < 0.97 && !Strides.hostile(player, entity)) {
            continue;
         }
         double score = distance * 0.12 + (1.0 - cosine) * 6.0;
         if (score < least
            && player.level().clip(new ClipContext(eye, eye.add(to), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) {
            least = score;
            best = entity;
         }
      }
      return best;
   }

   private static void pounce(LocalPlayer player) {
      Entity target = player.level().getEntity(state.target());
      player.fallDistance = 0.0F;
      if (target == null || !target.isAlive() && latched < 0 || latched < 0 && ticks > 18) {
         set(player, Mode.LEAP);
         return;
      }
      Vec3 to = target.position().add(0.0, target.getBbHeight() * 0.35, 0.0).subtract(player.position());
      Vec3 flat = new Vec3(to.x, 0.0, to.z);
      Vec3 ahead = flat.lengthSqr() < 1.0E-4 ? heading(player) : flat.normalize();
      if (latched < 0) {
         double gap = Math.sqrt(target.getBoundingBox().distanceToSqr(player.position().add(0.0, 0.7, 0.0)));
         if (gap < 1.1) {
            latched = 0;
         } else {
            player.setDeltaMovement(to.normalize().scale(Math.min(RetroConfig.get(RetroConfig.POUNCE_SPEED), gap + 0.2)));
         }
      }
      if (latched >= 0) {
         if (++latched > Strides.SLASHES * Strides.SLASH_INTERVAL + 3 || !target.isAlive()) {
            player.setDeltaMovement(ahead.x * -0.35, 0.46, ahead.z * -0.35);
            set(player, Mode.LEAP);
            return;
         }
         Vec3 perch = target.position().subtract(ahead.scale(target.getBbWidth() * 0.5 + 0.55)).add(0.0, 0.25, 0.0);
         player.setDeltaMovement(perch.subtract(player.position()).scale(0.4));
      }
      player.hasImpulse = true;
   }
}
