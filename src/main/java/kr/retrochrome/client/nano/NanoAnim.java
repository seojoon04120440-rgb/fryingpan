package kr.retrochrome.client.nano;

import com.chromeware.cyberware.ImplantDisplay;
import java.util.Map;
import java.util.WeakHashMap;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.client.strider.StrideAnim;
import kr.retrochrome.nano.Nano;
import kr.retrochrome.nano.Nano.State;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 나노 코어의 박자(칼날이 자라고, 베고, 뭉치고, 흩어지는 시간)와 3인칭 자세. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class NanoAnim {
   private static final Map<Player, NanoAnim> ALL = new WeakHashMap<>();
   private static final int LONG = 10000;
   private static final int TRACK = 8;
   private static final float FORM = 9.0F;
   private static final float MELT = 6.0F;
   private boolean out;
   private float form;
   private float formO;
   private float grains = 1.0F;
   private float grainsO = 1.0F;
   private int slash = LONG;
   private int kind;
   private int charge = -1;
   private float power;
   private int hit = LONG;
   private int part;
   private int dash = LONG;
   private int settled = LONG;
   private final Vec3[] track = new Vec3[TRACK];
   private long seenSlash = -1000L;
   private long seenHit = -1000L;
   private long seenDash = -1000L;

   static NanoAnim of(Player player) {
      return ALL.computeIfAbsent(player, key -> new NanoAnim());
   }

   public static boolean known(Player player) {
      return ALL.containsKey(player);
   }

   static boolean shown(Player player) {
      return !ImplantDisplay.hidden(player, Retro.NANO_CORE.id);
   }

   public static void forget() {
      ALL.clear();
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent.Post event) {
      if (event.getEntity() instanceof AbstractClientPlayer player && player.level().isClientSide() && (Nano.active(player) || ALL.containsKey(player))) {
         of(player).update(player);
      }
   }

   private void update(AbstractClientPlayer player) {
      State state = Nano.state(player);
      long now = player.level().getGameTime();
      boolean active = Nano.active(player);
      this.out = active && Nano.out(player);
      this.formO = this.form;
      boolean whole = this.form >= 1.0F;
      this.form = Mth.clamp(this.form + (this.out ? 1.0F / FORM : -1.0F / MELT), 0.0F, 1.0F);
      this.settled = this.form < 1.0F ? -1 : whole ? this.settled + 1 : 0;
      this.grainsO = this.grains;
      this.grains = Mth.lerp(0.35F, this.grains, state.grains() / (float)Nano.FULL);
      this.slash++;
      this.hit++;
      this.dash++;
      if (state.slash() != this.seenSlash) {
         this.seenSlash = state.slash();
         // 내가 휘두른 것은 누른 순간 이미 움직였다.
         if (now - state.slash() < 10L && (this.slash > 5 || state.kind() != this.kind)) {
            this.begin(state.kind(), state.power());
         }
      }
      if (state.hit() != this.seenHit) {
         this.seenHit = state.hit();
         if (now - state.hit() < 10L) {
            this.hit = 0;
            this.part = state.part();
         }
      }
      if (state.dash() != this.seenDash) {
         this.seenDash = state.dash();
         if (now - state.dash() < 10L && this.dash > 5) {
            this.dash = 0;
         }
      }
      boolean charging = this.out && state.charge() >= 0L && (this.kind != Nano.GREAT || this.slash > 4);
      this.charge = !charging ? -1 : this.charge < 0 ? 0 : this.charge + 1;
      System.arraycopy(this.track, 0, this.track, 1, TRACK - 1);
      this.track[0] = player.position();
   }

   void begin(int kind, float power) {
      this.slash = 0;
      this.kind = kind;
      this.power = power;
      this.charge = -1;
   }

   void scatter() {
      this.dash = 0;
   }

   int charging() {
      return this.charge;
   }

   float form(float tick) {
      return Mth.lerp(tick, this.formO, this.form);
   }

   float grains(float tick) {
      return Mth.lerp(tick, this.grainsO, this.grains);
   }

   float slash(float tick) {
      return this.slash + tick;
   }

   int kind() {
      return this.kind;
   }

   float hit(float tick) {
      return this.hit + tick;
   }

   int part() {
      return this.part;
   }

   float dash(float tick) {
      return this.dash + tick;
   }

   /** ago 틱 전의 위치. */
   Vec3 past(Player player, float tick, float ago) {
      // track[0] 은 이번 틱이 끝난 위치, track[1] 은 이번 틱이 시작한 위치.
      float back = 1.0F - tick + ago;
      int index = Mth.clamp((int)back, 0, TRACK - 2);
      Vec3 near = this.track[index];
      Vec3 far = this.track[index + 1];
      return near == null || far == null || near.distanceToSqr(far) > 64.0 ? player.getPosition(tick) : near.lerp(far, Mth.clamp(back - index, 0.0F, 1.0F));
   }

   static float ease(float value) {
      float t = Mth.clamp(value, 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   /** 칼날 한 자루의 지금 모양. solid 만큼 뿌리부터 금속으로 굳어 있다. */
   record Shape(float length, float width, float thick, float form, float solid, float sheen, float lend, boolean wide) {
   }

   Shape shape(Player player, HumanoidArm side, float tick) {
      boolean main = Nano.main(player) == side;
      boolean both = Nano.fits(player, HumanoidArm.RIGHT) && Nano.fits(player, HumanoidArm.LEFT);
      float size = this.grains(tick);
      float grow = 0.0F;
      float melt = 0.0F;
      float lend = 0.0F;
      float sheen = this.settled < 0 ? 0.0F : (this.settled + tick) / 6.0F;
      if (this.charge >= 0) {
         float time = this.charge + tick;
         grow = Nano.growth(time);
         melt = grow >= 1.0F ? 0.0F : Math.min(1.0F, time / 3.0F);
         lend = ease(time / 7.0F);
         float done = time - 2.0F - kr.retrochrome.RetroConfig.ticks(kr.retrochrome.RetroConfig.NANO_CHARGE);
         sheen = done >= 0.0F ? done / 5.0F : 0.0F;
      } else if (this.kind == Nano.GREAT && this.slash(tick) < Nano.GREAT_REST + 4.0F) {
         float time = this.slash(tick);
         float back = ease((time - 8.0F) / 8.0F);
         grow = this.power * (1.0F - back);
         lend = 1.0F - ease((time - 10.0F) / 7.0F);
         melt = time < 8.0F ? 0.0F : Mth.sin(Math.min(1.0F, (time - 8.0F) / 11.0F) * Mth.PI);
         sheen = 0.0F;
      }
      float small = 10.5F + 5.0F * size;
      float form = this.form(tick);
      // 굳은 곳은 알갱이가 쌓이는 곳을 뒤따라 올라간다.
      float solid = Mth.clamp((form - 0.35F) / 0.65F, 0.0F, 1.0F);
      if (melt > 0.0F) {
         solid = this.charge >= 0 ? Math.max(1.0F - melt * 1.4F, grow * 0.92F) : 1.0F - melt * 0.75F;
      }
      if (!main) {
         return new Shape(small, 1.5F, 0.34F, form, both && lend > 0.0F ? Math.min(solid, 1.0F - lend * 1.5F) : solid, lend > 0.0F ? 0.0F : sheen, both ? lend : 0.0F, Nano.covers(player, side));
      }
      float reach = Mth.lerp(ease(grow), small, 24.0F + 8.0F * size);
      return new Shape(reach, Mth.lerp(ease(grow), 1.5F, 3.1F), Mth.lerp(ease(grow), 0.34F, 0.7F), form, solid, sheen, 0.0F, Nano.covers(player, side));
   }

   /** +y 가 along 을 향하고 칼날의 날이 edge 쪽을 보게 돌린 각도. */
   static Quaternionf aim(Vector3f along, Vector3f edge) {
      Vector3f y = new Vector3f(along).normalize();
      Vector3f z = new Vector3f(edge).fma(-edge.dot(y), y);
      if (z.lengthSquared() < 1.0E-5F) {
         z.set(0.0F, 0.0F, 1.0F).fma(-y.z, y);
      }
      z.normalize();
      Vector3f x = new Vector3f(y).cross(z);
      return new Quaternionf().setFromNormalized(new Matrix3f(x, y, z));
   }

   /** 모델 좌표(+x 왼쪽, +y 아래, -z 앞)에서, 앞을 기준으로 옆으로 turn, 위로 lift 만큼 기운 방향. */
   private static Vector3f toward(float turn, float lift) {
      return new Vector3f(Mth.sin(turn) * Mth.cos(lift), -Mth.sin(lift), -Mth.cos(turn) * Mth.cos(lift));
   }

   /** 베는 동안의 팔 각도. s 는 왼팔이면 1, 오른팔이면 -1. */
   static Quaternionf swing(float s, float time) {
      float t = Mth.clamp((time + 0.6F) / 4.2F, 0.0F, 1.0F);
      float at = 1.0F - (1.0F - t) * (1.0F - t);
      float turn = s * Mth.lerp(at, 1.35F, -1.25F);
      float lift = Mth.lerp(at, 0.62F, -0.42F);
      return aim(toward(turn, lift), new Vector3f(-s * Mth.cos(turn), 0.42F, -s * Mth.sin(turn)));
   }

   static float swinging(float time) {
      return ease(time / 0.9F) * (1.0F - ease((time - 4.6F) / 4.0F));
   }

   /** 대검을 모으는 자세: 몸을 틀고 칼을 몸 뒤로 길게 끈다. */
   private static Quaternionf load(float s) {
      return aim(toward(s * 2.2F, -0.3F), new Vector3f(0.0F, 1.0F, 0.0F));
   }

   private static Quaternionf raised(float s) {
      return aim(toward(s * 0.75F, 1.2F), new Vector3f(0.0F, 0.36F, -0.93F));
   }

   private static Quaternionf slammed(float s, float lift) {
      return aim(toward(-s * 0.1F, lift), new Vector3f(0.0F, Mth.cos(lift), -Mth.sin(lift)));
   }

   private static float strike(float time) {
      float t = Mth.clamp((time + 0.4F) / Nano.GREAT_LAND, 0.0F, 1.0F);
      return t * Mth.sqrt(t);
   }

   /** 뒤에서 머리 위를 크게 돌아 앞의 땅으로 내려찍는다. */
   static Quaternionf chop(float s, float time) {
      float t = strike(time);
      return t < 0.4F ? load(s).slerp(raised(s), t / 0.4F) : raised(s).slerp(slammed(s, -0.6F), (t - 0.4F) / 0.6F);
   }

   /** 칼이 없는 손: 가슴 앞을 가로질러 칼자루 쪽에 두었다가 함께 내려친다. s 는 칼을 든 쪽. */
   private static Quaternionf support(float s, float time) {
      Quaternionf across = aim(toward(s * 0.95F, -0.42F), new Vector3f(0.0F, 1.0F, 0.0F));
      return time < 0.0F ? across : across.slerp(slammed(-s, -0.5F), strike(time));
   }

   static float chopping(float time) {
      return 1.0F - ease((time - 8.0F) / 7.0F);
   }

   public static void pose(AbstractClientPlayer player, PlayerModel<?> model, float tick) {
      NanoAnim anim = ALL.get(player);
      if (anim == null) {
         return;
      }
      float form = anim.form(tick);
      if (form <= 0.0F) {
         return;
      }
      float crawl = StrideAnim.weight(player, tick);
      float ready = ease(form * 3.0F) * (1.0F - crawl);
      Quaternionf look = new Quaternionf().rotationYXZ(model.head.yRot, model.head.xRot * 0.9F, 0.0F);
      HumanoidArm main = Nano.main(player);
      float lead = main == HumanoidArm.LEFT ? 1.0F : -1.0F;
      boolean both = Nano.fits(player, HumanoidArm.RIGHT) && Nano.fits(player, HumanoidArm.LEFT);
      anim.stance(player, model, lead, tick, 1.0F - crawl);
      for (HumanoidArm side : HumanoidArm.values()) {
         boolean left = side == HumanoidArm.LEFT;
         float s = left ? 1.0F : -1.0F;
         ModelPart arm = left ? model.leftArm : model.rightArm;
         if (!Nano.fits(player, side)) {
            (left ? model.leftSleeve : model.rightSleeve).copyFrom(arm);
            continue;
         }
         float sway = Mth.sin((player.tickCount + tick) * 0.08F + s) * 0.03F;
         turn(arm, aim(toward(s * 0.42F, -0.72F + sway), new Vector3f(0.35F * s, 0.2F, -1.0F)), ready * 0.9F);
         if (side == main || both) {
            if (anim.charge >= 0) {
               float time = anim.charge + tick;
               turn(arm, side == main ? load(s) : support(lead, -1.0F), ease(time / 6.0F));
            } else if (anim.kind == Nano.GREAT) {
               float time = anim.slash(tick);
               float weight = chopping(time);
               if (weight > 0.0F) {
                  turn(arm, look.mul(side == main ? chop(s, time) : support(lead, time), new Quaternionf()), weight);
               }
            }
         }
         if (anim.kind == (left ? Nano.LEFT : Nano.RIGHT) && anim.charge < 0) {
            float time = anim.slash(tick);
            float weight = swinging(time);
            if (weight > 0.0F) {
               turn(arm, look.mul(swing(s, time), new Quaternionf()), weight);
            }
         }
         (left ? model.leftSleeve : model.rightSleeve).copyFrom(arm);
      }
   }

   /** 칼을 따라 어깨를 틀고, 대검일 때는 다리를 앞뒤로 벌려 버틴다. */
   private void stance(Player player, PlayerModel<?> model, float lead, float tick, float upright) {
      if (upright < 0.99F) {
         return;
      }
      float twist = 0.0F;
      float brace = 0.0F;
      if (this.charge >= 0) {
         brace = ease((this.charge + tick) / 6.0F);
         twist = -lead * 0.7F * brace;
      } else {
         float time = this.slash(tick);
         if (this.kind == Nano.GREAT) {
            brace = chopping(time);
            twist = -lead * Mth.lerp(strike(time), 0.7F, -0.4F) * brace;
         } else {
            float at = Mth.clamp((time + 0.6F) / 4.2F, 0.0F, 1.0F);
            twist = (this.kind == Nano.LEFT ? -1.0F : 1.0F) * Mth.lerp(1.0F - (1.0F - at) * (1.0F - at), 0.35F, -0.4F) * swinging(time);
         }
      }
      if (twist != 0.0F) {
         model.body.yRot += twist;
         model.rightArm.x = -Mth.cos(twist) * 5.0F;
         model.rightArm.z += Mth.sin(twist) * 5.0F;
         model.leftArm.x = Mth.cos(twist) * 5.0F;
         model.leftArm.z -= Mth.sin(twist) * 5.0F;
         model.jacket.copyFrom(model.body);
      }
      float still = brace * (1.0F - Math.min(1.0F, player.walkAnimation.speed(tick) * 2.0F));
      if (still > 0.0F && player.onGround()) {
         ModelPart back = lead > 0.0F ? model.leftLeg : model.rightLeg;
         ModelPart front = lead > 0.0F ? model.rightLeg : model.leftLeg;
         back.xRot = Mth.lerp(still, back.xRot, 0.5F);
         front.xRot = Mth.lerp(still, front.xRot, -0.42F);
         model.leftPants.copyFrom(model.leftLeg);
         model.rightPants.copyFrom(model.rightLeg);
      }
   }

   /** 네 발로 달릴 때 칼날을 팔뚝 뒤로 접는 정도. 베는 동안에는 편다. */
   float fold(Player player, HumanoidArm side, float tick) {
      float crawl = StrideAnim.weight(player, tick);
      float use = this.charge >= 0 ? ease((this.charge + tick) / 4.0F)
         : this.kind == Nano.GREAT ? chopping(this.slash(tick))
         : this.kind == (side == HumanoidArm.LEFT ? Nano.LEFT : Nano.RIGHT) ? swinging(this.slash(tick)) : 0.0F;
      return crawl * (1.0F - use);
   }

   private static void turn(ModelPart part, Quaternionf goal, float weight) {
      if (weight <= 0.0F) {
         return;
      }
      Matrix3f m = new Matrix3f().rotation(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).slerp(goal, Math.min(1.0F, weight)));
      part.setRotation((float)Math.atan2(m.m12, m.m22), (float)Math.asin(Mth.clamp(-m.m02, -1.0F, 1.0F)), (float)Math.atan2(m.m01, m.m00));
   }
}
