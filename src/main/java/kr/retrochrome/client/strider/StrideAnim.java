package kr.retrochrome.client.strider;

import com.chromeware.body.BodyPart;
import com.chromeware.body.LimbAttachments;
import com.chromeware.cyberware.ArmImplants;
import com.chromeware.cyberware.CyberwareItems;
import com.chromeware.cyberware.ImplantDisplay;
import com.chromeware.mantis.MantisImplant;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.WeakHashMap;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.strider.Strides;
import kr.retrochrome.strider.Strides.Mode;
import kr.retrochrome.strider.Strides.State;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 네 발 자세. 모델 좌표(1칸 = 16, y 는 아래로, 앞은 -z)로 계산한다. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class StrideAnim {
   /** 한 다리의 관절 위치. */
   static final class Leg {
      final Vector3f hip = new Vector3f();
      final Vector3f foot = new Vector3f();
      final Vector3f shank = new Vector3f();
      final Vector3f pole = new Vector3f();
   }

   private static final Map<Player, StrideAnim> ALL = new WeakHashMap<>();
   private static final float FLOOR = 24.0F;
   /** 서 있을 때 다리가 길어진 만큼 몸이 올라가는 높이. */
   private static final float LIFT = 2.0F;
   private static final float PALM = 86.0F * Mth.DEG_TO_RAD;
   static final Leg LEFT = new Leg();
   static final Leg RIGHT = new Leg();
   static float shown;
   static boolean blades;
   static boolean claws;

   private float weight;
   private float weightO;
   private float phase;
   private float phaseO;
   private float leap;
   private float leapO;
   private float pounce;
   private float pounceO;
   private float skid;
   private float skidO;
   private float lean;
   private float leanO;
   private float fall;
   private float fallO;
   private int slash;
   private boolean low;
   private Vec3 heading = Vec3.ZERO;
   private Vec3 last;
   private final Vector3f forward = new Vector3f(0.0F, 0.0F, 1.0F);
   private final Vector3f forwardO = new Vector3f(0.0F, 0.0F, 1.0F);
   private final Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F);
   private final Vector3f upO = new Vector3f(0.0F, 1.0F, 0.0F);
   private final Vector3f anchor = new Vector3f();
   private final Vector3f anchorO = new Vector3f();

   public static boolean wears(LivingEntity entity) {
      return entity instanceof Player player
         && Retro.MANTID_STRIDERS.installed(player)
         && !ImplantDisplay.hidden(player, Retro.MANTID_STRIDERS.id)
         && !LimbAttachments.get(player).isMissing(BodyPart.LEFT_LEG)
         && !LimbAttachments.get(player).isMissing(BodyPart.RIGHT_LEG);
   }

   public static float weight(Entity entity, float tick) {
      StrideAnim anim = entity instanceof Player ? ALL.get(entity) : null;
      return anim == null ? 0.0F : smooth(Mth.lerp(tick, anim.weightO, anim.weight));
   }

   /** 걸음 박자. */
   public static float gait(Player player, float tick) {
      return phase(player, tick);
   }

   static float phase(Player player, float tick) {
      StrideAnim anim = ALL.get(player);
      return anim == null ? 0.0F : Mth.lerp(tick, anim.phaseO, anim.phase);
   }

   static float lean(Player player, float tick) {
      StrideAnim anim = ALL.get(player);
      return anim == null ? 0.0F : Mth.lerp(tick, anim.leanO, anim.lean);
   }

   static float leap(Player player, float tick) {
      StrideAnim anim = ALL.get(player);
      return anim == null ? 0.0F : Mth.lerp(tick, anim.leapO, anim.leap);
   }

   static float pounce(Player player, float tick) {
      StrideAnim anim = ALL.get(player);
      return anim == null ? 0.0F : Mth.lerp(tick, anim.pounceO, anim.pounce);
   }

   static float slash(Player player, float tick) {
      StrideAnim anim = ALL.get(player);
      return anim == null ? 0.0F : anim.slash + tick;
   }

   private static float smooth(float value) {
      return value * value * (3.0F - 2.0F * value);
   }

   public static void forget() {
      ALL.clear();
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent.Post event) {
      if (event.getEntity() instanceof AbstractClientPlayer player && player.level().isClientSide()) {
         State state = Strides.state(player);
         StrideAnim anim = ALL.get(player);
         if (anim == null) {
            if (state.mode() == Mode.NONE) {
               return;
            }
            ALL.put(player, anim = new StrideAnim());
         }
         anim.update(player, state);
      }
   }

   private void update(AbstractClientPlayer player, State state) {
      Mode mode = state.mode();
      boolean on = mode != Mode.NONE;
      if (this.low != on) {
         this.low = on;
         player.refreshDimensions();
      }
      this.weightO = this.weight;
      this.phaseO = this.phase;
      this.leapO = this.leap;
      this.pounceO = this.pounce;
      this.skidO = this.skid;
      this.leanO = this.lean;
      this.fallO = this.fall;
      this.forwardO.set(this.forward);
      this.upO.set(this.up);
      this.anchorO.set(this.anchor);
      Vec3 now = player.position();
      Vec3 moved = this.last == null ? Vec3.ZERO : now.subtract(this.last);
      this.last = now;
      if (moved.lengthSqr() > 16.0) {
         moved = Vec3.ZERO;
      }
      float speed = (float)moved.length();
      boolean start = on && this.weight == 0.0F;
      this.weight = Mth.clamp(this.weight + (on ? 0.25F : -0.2F), 0.0F, 1.0F);
      this.leap = Mth.clamp(this.leap + (mode == Mode.LEAP || mode == Mode.POUNCE ? 0.34F : -0.34F), 0.0F, 1.0F);
      Entity target = mode == Mode.POUNCE ? player.level().getEntity(state.target()) : null;
      boolean on_target = target != null && target.getBoundingBox().distanceToSqr(now.add(0.0, 0.7, 0.0)) < 2.6;
      this.pounce = Mth.clamp(this.pounce + (on_target ? 0.4F : -0.3F), 0.0F, 1.0F);
      this.slash = on_target ? this.slash + 1 : 0;
      this.fall += ((float)Mth.clamp(-moved.y * 2.5, -1.0, 1.0) - this.fall) * 0.35F;
      if (!on && this.weight == 0.0F) {
         this.heading = Vec3.ZERO;
         this.skid = 0.0F;
         this.lean = 0.0F;
         this.up.set(0.0F, 1.0F, 0.0F);
         this.anchor.zero();
         return;
      }
      float before = this.phase;
      if (mode == Mode.GALLOP || mode == Mode.WALL) {
         this.phase += Math.min(0.24F, speed / (1.7F + speed * 1.6F));
      }
      Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot());
      Vector3f ahead = new Vector3f((float)look.x, 0.0F, (float)look.z);
      Vector3f above = new Vector3f(0.0F, 1.0F, 0.0F);
      Vector3f hold = new Vector3f();
      if (mode == Mode.WALL && state.wall() >= 0) {
         Direction side = Direction.from2DDataValue(state.wall());
         above.set(-side.getStepX(), 0.0F, -side.getStepZ());
         ahead.set((float)moved.x, (float)moved.y, (float)moved.z);
         ahead.fma(-ahead.dot(above), above);
         if (ahead.lengthSquared() < 1.0E-3F) {
            ahead.set(0.0F, 1.0F, 0.0F);
         }
         hold.set(side.getStepX() * 0.24F, 0.75F, side.getStepZ() * 0.24F);
      } else if (target != null) {
         Vec3 to = target.position().subtract(now);
         if (to.x * to.x + to.z * to.z > 0.01) {
            ahead.set((float)to.x, on_target ? 0.0F : (float)to.y * 0.6F, (float)to.z);
         }
      } else if (moved.x * moved.x + moved.z * moved.z > 0.01) {
         ahead.set((float)moved.x, mode == Mode.LEAP ? (float)Mth.clamp(moved.y * 0.55, -0.5, 0.6) : 0.0F, (float)moved.z);
      }
      ahead.normalize();
      // 갑자기 방향을 틀면 발톱으로 긁으며 미끄러진다.
      Vec3 flat = new Vec3(moved.x, 0.0, moved.z);
      boolean ground = player.onGround();
      boolean turning = mode == Mode.GALLOP && ground && flat.length() > 0.22 && flat.normalize().dot(look) < 0.55;
      boolean braking = !on && ground && flat.length() > 0.2;
      this.skid = Mth.clamp(this.skid + (turning ? 0.5F : braking ? 0.35F : -0.2F), 0.0F, 1.0F);
      if ((turning || braking) && this.skid > 0.3F) {
         scrape(player, moved);
      }
      float side = (float)(look.x * flat.z - look.z * flat.x);
      this.lean += ((mode == Mode.GALLOP ? Mth.clamp(side * 1.6F, -0.45F, 0.45F) : 0.0F) - this.lean) * 0.35F;
      float follow = start ? 1.0F : turning ? 0.25F : 0.45F;
      blend(this.forward, ahead, follow);
      blend(this.up, above, start ? 1.0F : 0.4F);
      this.anchor.lerp(hold, start ? 1.0F : 0.4F);
      if (start) {
         this.forwardO.set(this.forward);
      }
      if (mode == Mode.GALLOP && ground || mode == Mode.WALL) {
         for (float beat : new float[]{0.0F, 0.5F}) {
            if (Mth.floor(this.phase + beat) != Mth.floor(before + beat)) {
               step(player, state, beat == 0.0F);
            }
         }
      }
   }

   private static void blend(Vector3f value, Vector3f goal, float amount) {
      if (value.dot(goal) < -0.98F) {
         value.add(0.05F, 0.02F, 0.03F);
      }
      value.lerp(goal, amount);
      if (value.lengthSquared() < 1.0E-4F) {
         value.set(goal);
      }
      value.normalize();
   }

   private static void scrape(AbstractClientPlayer player, Vec3 moved) {
      RandomSource random = player.getRandom();
      BlockPos below = player.getOnPos();
      BlockState block = player.level().getBlockState(below);
      for (int i = 0; i < 7; i++) {
         double x = player.getX() + (random.nextDouble() - 0.5) * 1.1;
         double z = player.getZ() + (random.nextDouble() - 0.5) * 1.1;
         player.level().addParticle(i % 2 == 0 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CRIT, x, player.getY() + 0.06, z,
            moved.x * 0.9 + random.nextGaussian() * 0.12, 0.12 + random.nextDouble() * 0.25, moved.z * 0.9 + random.nextGaussian() * 0.12);
         if (!block.isAir()) {
            player.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, block), x, player.getY() + 0.1, z, moved.x * 4.0, 1.5, moved.z * 4.0);
         }
      }
      if (player.tickCount % 4 == 0) {
         player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.22F, 1.7F + random.nextFloat() * 0.2F, false);
      }
   }

   private static void step(AbstractClientPlayer player, State state, boolean hind) {
      RandomSource random = player.getRandom();
      player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 0.35F, (hind ? 1.25F : 1.55F) + random.nextFloat() * 0.15F, false);
      BlockPos touched = state.wall() >= 0 && state.mode() == Mode.WALL
         ? BlockPos.containing(player.getX(), player.getY() + 0.5, player.getZ()).relative(Direction.from2DDataValue(state.wall()))
         : player.getOnPos();
      BlockState block = player.level().getBlockState(touched);
      if (block.isAir()) {
         return;
      }
      Direction side = state.mode() == Mode.WALL && state.wall() >= 0 ? Direction.from2DDataValue(state.wall()) : null;
      for (int i = 0; i < 4; i++) {
         double x = player.getX() + (random.nextDouble() - 0.5) * 0.6 + (side == null ? 0.0 : side.getStepX() * 0.28);
         double y = player.getY() + (side == null ? 0.05 : random.nextDouble() * 1.2);
         double z = player.getZ() + (random.nextDouble() - 0.5) * 0.6 + (side == null ? 0.0 : side.getStepZ() * 0.28);
         player.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, block), x, y, z, 0.0, 0.6, 0.0);
         if (side != null && i < 2) {
            player.level().addParticle(ParticleTypes.CRIT, x, y, z, side.getStepX() * -0.2, 0.1, side.getStepZ() * -0.2);
         }
      }
   }

   /** 원래 자세가 다 정해진 뒤에 불린다. 서 있을 때의 다리 관절도 여기서 정한다. */
   public static void pose(AbstractClientPlayer player, PlayerModel<?> model, PoseStack stack, float tick) {
      boolean worn = wears(player);
      StrideAnim anim = ALL.get(player);
      float weight = anim == null ? 0.0F : smooth(Mth.lerp(tick, anim.weightO, anim.weight));
      shown = weight;
      // 원작 칼날을 펴고 있으면 그 칼날이 보이므로 따로 그리지 않는다.
      claws = !MantisImplant.deployed(player);
      blades = weight > 0.0F && ArmImplants.has(player, item -> item.is(CyberwareItems.MANTIS_BLADES));
      if (!worn && weight <= 0.0F) {
         return;
      }
      if (worn && upright(player)) {
         stack.translate(0.0F, -LIFT / 16.0F * (1.0F - weight), 0.0F);
      }
      stand(player, model.leftLeg, LEFT, 1.0F, tick);
      stand(player, model.rightLeg, RIGHT, -1.0F, tick);
      if (weight > 0.0F) {
         anim.orient(player, stack, tick, weight);
         anim.crawl(player, model, tick, weight);
         model.hat.copyFrom(model.head);
         model.jacket.copyFrom(model.body);
         model.leftSleeve.copyFrom(model.leftArm);
         model.rightSleeve.copyFrom(model.rightArm);
      }
      if (worn || weight > 0.0F) {
         follow(model.leftLeg, LEFT, worn ? 1.0F : weight);
         follow(model.rightLeg, RIGHT, worn ? 1.0F : weight);
         model.leftPants.copyFrom(model.leftLeg);
         model.rightPants.copyFrom(model.rightLeg);
      }
      if (worn) {
         model.leftLeg.visible = model.rightLeg.visible = model.leftPants.visible = model.rightPants.visible = false;
      }
   }

   /** 서거나 걷거나 앉아 있을 때는 원래 다리의 움직임을 따라간다. */
   private static void stand(AbstractClientPlayer player, ModelPart part, Leg leg, float side, float tick) {
      leg.hip.set(part.x, part.y + 0.4F, part.z);
      if (upright(player)) {
         float walk = Math.min(1.0F, player.walkAnimation.speed(tick));
         float cycle = player.walkAnimation.position(tick) * 0.6662F + (side > 0.0F ? Mth.PI : 0.0F);
         // 앞으로 나가는 동안만 발을 들고, 뒤로 밀 때는 땅에 붙인다.
         float lift = Math.max(0.0F, Mth.sin(cycle)) * walk * 4.0F;
         float swing = Mth.sin(Mth.clamp(part.xRot, -1.3F, 1.3F));
         float floor = Math.max(FLOOR, part.y + 12.0F) + LIFT;
         leg.foot.set(part.x + side * 0.4F, floor - lift, part.z + swing * 7.5F - 1.6F);
         leg.shank.set(side * 0.1F, -0.9F, 0.42F + swing * 0.3F + lift * 0.06F).normalize();
         leg.pole.set(side * 0.1F, 0.0F, -1.0F);
      } else {
         Matrix3f turn = new Matrix3f().rotateZYX(part.zRot, part.yRot, part.xRot);
         turn.transform(leg.foot.set(side * 0.5F, 11.8F, 0.0F)).add(part.x, part.y, part.z);
         turn.transform(leg.shank.set(0.0F, -0.94F, 0.34F));
         turn.transform(leg.pole.set(side * 0.2F, 0.0F, -1.0F));
      }
   }

   private static boolean upright(AbstractClientPlayer player) {
      return (player.getPose() == Pose.STANDING || player.getPose() == Pose.CROUCHING) && !player.isPassenger();
   }

   private static void follow(ModelPart part, Leg leg, float weight) {
      Vector3f way = new Vector3f(leg.foot).sub(leg.hip).normalize();
      place(part, leg.hip.x, leg.hip.y, leg.hip.z, (float)Math.asin(Mth.clamp(way.z, -1.0F, 1.0F)), 0.0F, (float)Math.atan2(-way.x, way.y), weight);
   }

   private void orient(AbstractClientPlayer player, PoseStack stack, float tick, float weight) {
      Vector3f ahead = new Vector3f(this.forwardO).lerp(this.forward, tick);
      Vector3f above = new Vector3f(this.upO).lerp(this.up, tick);
      if (ahead.lengthSquared() < 1.0E-4F || above.lengthSquared() < 1.0E-4F) {
         return;
      }
      above.normalize();
      Vector3f right = new Vector3f(ahead).cross(above);
      if (right.lengthSquared() < 1.0E-4F) {
         right.set(1.0F, 0.0F, 0.0F).cross(above);
      }
      right.normalize();
      above.set(right).cross(ahead).normalize();
      ahead.set(above).cross(right).normalize();
      // 모델의 -z 가 앞, -y 가 위, +x 가 왼쪽.
      Quaternionf goal = new Quaternionf().setFromNormalized(new Matrix3f(
         new Vector3f(right).negate(), new Vector3f(above).negate(), new Vector3f(ahead).negate()
      ));
      goal.rotateZ(Mth.lerp(tick, this.leanO, this.lean) * 0.8F);
      float yaw = Mth.rotLerp(tick, player.yBodyRotO, player.yBodyRot);
      Quaternionf base = new Quaternionf().rotationY((180.0F - yaw) * Mth.DEG_TO_RAD).rotateZ(Mth.PI);
      Quaternionf inverse = new Quaternionf(base).conjugate();
      Quaternionf turn = new Quaternionf(inverse).mul(goal);
      Vector3f shift = new Vector3f(this.anchorO).lerp(this.anchor, tick).mul(weight / 0.9375F);
      inverse.transform(shift);
      stack.translate(shift.x, 1.501F + shift.y, shift.z);
      stack.mulPose(new Quaternionf().slerp(turn, weight));
      stack.translate(0.0F, -1.501F, 0.0F);
   }

   private void crawl(AbstractClientPlayer player, PlayerModel<?> model, float tick, float weight) {
      float leap = smooth(Mth.lerp(tick, this.leapO, this.leap));
      float grip = smooth(Mth.lerp(tick, this.pounceO, this.pounce));
      float skid = smooth(Mth.lerp(tick, this.skidO, this.skid));
      float fall = Mth.lerp(tick, this.fallO, this.fall);
      float cycle = Mth.lerp(tick, this.phaseO, this.phase);
      float run = (1.0F - leap) * (1.0F - skid * 0.8F);
      float wave = Mth.sin(cycle * Mth.TWO_PI);
      float beat = Mth.cos(cycle * Mth.TWO_PI);
      float reach = blades ? 3.0F : 0.0F;
      float neckHeight = 11.5F + reach + beat * 1.2F * run - skid * 2.0F + leap * 1.0F;
      float hipHeight = 13.5F + reach * 0.5F - beat * 1.4F * run - skid * 1.5F + leap * 1.0F;
      neckHeight = Mth.lerp(grip, neckHeight, 20.0F);
      hipHeight = Mth.lerp(grip, hipHeight, 11.0F);
      float pitch = (float)Math.acos(Mth.clamp((neckHeight - hipHeight) / 12.0F, -0.9F, 0.9F));
      float neckY = FLOOR - neckHeight;
      float neckZ = -6.5F * Mth.sin(pitch);
      float alongY = Mth.cos(pitch);
      float alongZ = Mth.sin(pitch);
      place(model.body, 0.0F, neckY, neckZ, pitch, 0.0F, wave * 0.05F * run, weight);

      float headYaw = Mth.clamp(Mth.wrapDegrees(player.getViewYRot(tick) - yaw(this.forward)), -70.0F, 70.0F) * Mth.DEG_TO_RAD;
      float headPitch = Mth.clamp(player.getViewXRot(tick), -60.0F, 45.0F) * Mth.DEG_TO_RAD;
      float wall = 1.0F - Math.abs(Mth.lerp(tick, this.upO.y, this.up.y));
      headYaw *= 1.0F - wall;
      headPitch = Mth.lerp(wall, headPitch, -0.25F);
      place(model.head, 0.0F, neckY + 1.5F * (1.0F - grip), neckZ - 1.0F, headPitch - 0.05F, headYaw, 0.0F, weight);

      this.arm(model.leftArm, 1.0F, cycle + 0.5F, neckY, neckZ, alongY, alongZ, leap, grip, skid, fall, tick, weight);
      this.arm(model.rightArm, -1.0F, cycle + 0.63F, neckY, neckZ, alongY, alongZ, leap, grip, skid, fall, tick, weight);
      this.leg(LEFT, 1.0F, cycle, neckY + alongY * 12.0F, neckZ + alongZ * 12.0F, leap, grip, skid, fall, weight);
      this.leg(RIGHT, -1.0F, cycle + 0.13F, neckY + alongY * 12.0F, neckZ + alongZ * 12.0F, leap, grip, skid, fall, weight);
   }

   private static float yaw(Vector3f direction) {
      return (float)(Mth.atan2(-direction.x, direction.z) * Mth.RAD_TO_DEG);
   }

   /** 땅을 딛고 뒤로 밀었다가, 들어서 앞으로 되돌아오는 발의 자리. x = 앞뒤, y = 들린 높이. */
   private static float[] stride(float cycle, float length, float lift) {
      float at = cycle - Mth.floor(cycle);
      if (at < 0.42F) {
         float t = at / 0.42F;
         return new float[]{Mth.lerp(t, -length, length), 0.0F};
      }
      float t = (at - 0.42F) / 0.58F;
      return new float[]{length * Mth.cos(t * Mth.PI), lift * Mth.sin(t * Mth.PI)};
   }

   private void arm(
      ModelPart part, float side, float cycle, float neckY, float neckZ, float alongY, float alongZ, float leap, float grip, float skid, float fall, float tick, float weight
   ) {
      float x = side * 5.0F;
      float y = neckY + alongY * 2.0F;
      float z = neckZ + alongZ * 2.0F;
      float[] step = stride(cycle, 6.5F, 3.5F);
      Vector3f way = new Vector3f(side * 1.5F, FLOOR - step[1] - y, step[0] - 1.0F).normalize();
      way.lerp(new Vector3f(side * 0.35F, 0.75F, -0.75F).normalize(), skid * 0.85F).normalize();
      // 뛰어오를 때는 앞으로 쭉 뻗고, 떨어질 때는 땅을 짚을 준비를 한다.
      way.lerp(new Vector3f(side * 0.12F, 0.12F + Math.max(0.0F, fall) * 0.75F, -1.0F).normalize(), leap).normalize();
      if (grip > 0.0F) {
         float time = (this.slash + tick) / (Strides.SLASH_INTERVAL * 2.0F) + (side > 0.0F ? 0.5F : 0.0F);
         float at = time - Mth.floor(time);
         float cut = at < 0.45F ? Mth.lerp(at / 0.45F, -1.0F, 1.0F) : Mth.lerp((at - 0.45F) / 0.55F, 1.0F, -1.0F);
         way.lerp(new Vector3f(-side * 0.35F * cut, 0.15F + 0.75F * cut, -1.0F).normalize(), grip).normalize();
      }
      Quaternionf plain = new Quaternionf().rotationZYX((float)Math.atan2(-way.x, way.y), 0.0F, (float)Math.asin(Mth.clamp(way.z, -1.0F, 1.0F)));
      // 손등이 앞을 보고 손바닥으로 땅을 짚도록 팔을 제 축으로 돌린다. 팔의 중심은 어깨에서 1만큼 바깥이라 그만큼 되돌린다.
      Quaternionf turned = new Quaternionf(plain).rotateY(side * PALM);
      Vector3f shift = plain.transform(new Vector3f(side, 0.0F, 0.0F)).sub(turned.transform(new Vector3f(side, 0.0F, 0.0F)));
      part.x = Mth.lerp(weight, part.x, x + shift.x);
      part.y = Mth.lerp(weight, part.y, y + shift.y);
      part.z = Mth.lerp(weight, part.z, z + shift.z);
      // JOML 의 getEulerAnglesZYX 는 이 버전에서 값이 틀려서 행렬에서 직접 각도를 뽑는다.
      Matrix3f matrix = new Matrix3f().rotation(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).slerp(turned, weight));
      part.setRotation(
         (float)Math.atan2(matrix.m12, matrix.m22), (float)Math.asin(Mth.clamp(-matrix.m02, -1.0F, 1.0F)), (float)Math.atan2(matrix.m01, matrix.m00)
      );
   }

   private void leg(Leg leg, float side, float cycle, float hipY, float hipZ, float leap, float grip, float skid, float fall, float weight) {
      float[] step = stride(cycle, 7.5F, 4.5F);
      Vector3f hip = new Vector3f(side * 2.0F, hipY, hipZ - 0.5F);
      Vector3f foot = new Vector3f(side * 2.8F, FLOOR - step[1] * 0.8F, hipZ + step[0] * 0.8F + 2.5F);
      Vector3f shank = new Vector3f(side * 0.06F, -0.85F, 0.45F + step[0] * 0.045F).normalize();
      Vector3f pole = new Vector3f(side * 0.18F, -0.15F, -1.0F);
      foot.lerp(new Vector3f(side * 4.5F, FLOOR, hipZ - 5.0F), skid);
      float tuck = Mth.clamp(fall * 1.3F, 0.0F, 1.0F);
      foot.lerp(new Vector3f(side * Mth.lerp(tuck, 2.2F, 3.0F), hipY + Mth.lerp(tuck, 5.5F, 11.0F), hipZ + Mth.lerp(tuck, 15.0F, -3.0F)), leap);
      shank.lerp(new Vector3f(0.0F, -0.35F - tuck * 0.5F, Mth.lerp(tuck, -1.0F, 0.6F)).normalize(), leap).normalize();
      if (grip > 0.0F) {
         foot.lerp(new Vector3f(side * 4.5F, FLOOR - 2.0F, hipZ - 4.0F), grip);
         shank.lerp(new Vector3f(side * 0.3F, -0.8F, 0.6F).normalize(), grip).normalize();
      }
      leg.hip.lerp(hip, weight);
      leg.foot.lerp(foot, weight);
      leg.shank.lerp(shank, weight).normalize();
      leg.pole.lerp(pole, weight);
   }

   private static void place(ModelPart part, float x, float y, float z, float xRot, float yRot, float zRot, float weight) {
      part.x = Mth.lerp(weight, part.x, x);
      part.y = Mth.lerp(weight, part.y, y);
      part.z = Mth.lerp(weight, part.z, z);
      part.xRot = turn(weight, part.xRot, xRot);
      part.yRot = turn(weight, part.yRot, yRot);
      part.zRot = turn(weight, part.zRot, zRot);
   }

   private static float turn(float weight, float from, float to) {
      return from + weight * (float)Math.IEEEremainder(to - from, Mth.TWO_PI);
   }

   static boolean own(Entity entity) {
      return entity == Minecraft.getInstance().player;
   }
}
