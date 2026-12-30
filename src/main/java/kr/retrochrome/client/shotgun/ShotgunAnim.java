package kr.retrochrome.client.shotgun;

import com.chromeware.cyberware.ImplantDisplay;
import java.util.Map;
import java.util.WeakHashMap;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.client.strider.StrideAnim;
import kr.retrochrome.shotgun.Shotgun;
import kr.retrochrome.shotgun.Shotgun.Barrel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** 샷건 한 팔의 움직임과 모양. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class ShotgunAnim {
   private static final Map<Player, ShotgunAnim[]> ALL = new WeakHashMap<>();
   private float out;
   private float outO;
   private int shot = 1000;
   private int load = -1;
   private int shells;
   private long seenShot = -1000L;
   private long seenLoad = -1L;

   static ShotgunAnim of(Player player, HumanoidArm side) {
      return ALL.computeIfAbsent(player, key -> new ShotgunAnim[]{new ShotgunAnim(), new ShotgunAnim()})[side.ordinal()];
   }

   public static boolean wears(Player player, HumanoidArm side) {
      return Shotgun.installed(player, side) && !ImplantDisplay.hidden(player, Retro.ARM_SHOTGUN.id);
   }

   public static void forget() {
      ALL.clear();
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent.Post event) {
      if (event.getEntity() instanceof AbstractClientPlayer player && player.level().isClientSide() && (Shotgun.installed(player) || ALL.containsKey(player))) {
         for (HumanoidArm side : HumanoidArm.values()) {
            of(player, side).update(player, side);
         }
      }
   }

   private void update(AbstractClientPlayer player, HumanoidArm side) {
      Barrel barrel = Shotgun.barrel(player, side);
      this.outO = this.out;
      this.out = Mth.clamp(this.out + (Shotgun.out(player, side) ? 0.2F : -0.2F), 0.0F, 1.0F);
      this.shot++;
      this.shells = barrel.shells();
      if (barrel.fired() != this.seenShot) {
         this.seenShot = barrel.fired();
         // 내가 쏜 것은 누른 순간 이미 움직였다.
         if (this.shot > 6 && Math.abs(player.level().getGameTime() - barrel.fired()) < 10L) {
            this.shot = 0;
         }
      }
      if (barrel.loading() != this.seenLoad) {
         this.seenLoad = barrel.loading();
         this.load = barrel.loading() >= 0L ? 0 : -1;
      } else if (this.load >= 0) {
         this.load++;
      }
   }

   void kick() {
      this.shot = 0;
   }

   boolean ready() {
      return this.shot >= Shotgun.interval() - 1;
   }

   float out(float tick) {
      return ease(Mth.lerp(tick, this.outO, this.out));
   }

   /** 반동. 쏜 순간 1 에서 빠르게 0 으로. */
   float recoil(float tick) {
      float at = this.shot + tick;
      return at > 7.0F ? 0.0F : (1.0F - at / 7.0F) * (1.0F - at / 7.0F);
   }

   float flash(float tick) {
      return Math.max(0.0F, 1.0F - (this.shot + tick) / 2.2F);
   }

   /** 급탄 진행. 급탄 중이 아니면 -1. */
   float load(float tick) {
      return this.load < 0 ? -1.0F : Mth.clamp((this.load + tick) / Shotgun.loadTicks(), 0.0F, 1.0F);
   }

   /** 쏠 때 팔을 드는 정도. 서 있으면 조금 오래, 네 발로 달릴 때는 잠깐만 든다. */
   private float raise(float tick, float crawl) {
      float at = this.shot + tick;
      float hold = Mth.lerp(crawl, 24.0F, 5.0F);
      return ease(at / 1.2F) * (1.0F - ease((at - hold) / Mth.lerp(crawl, 8.0F, 5.0F)));
   }

   static float ease(float value) {
      float t = Mth.clamp(value, 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   private static float bump(float t, float from, float to) {
      return ease((t - from) / 0.12F) * (1.0F - ease((t - to) / 0.12F));
   }

   /** 다른 자세가 모두 정해진 뒤, 쏘는 팔만 보는 쪽으로 든다. */
   public static void pose(AbstractClientPlayer player, PlayerModel<?> model, float tick) {
      if (!ALL.containsKey(player)) {
         return;
      }
      float crawl = StrideAnim.weight(player, tick);
      for (HumanoidArm side : HumanoidArm.values()) {
         ShotgunAnim anim = of(player, side);
         float out = anim.out(tick);
         if (out <= 0.0F || !wears(player, side)) {
            continue;
         }
         boolean left = side == HumanoidArm.LEFT;
         float s = left ? 1.0F : -1.0F;
         ModelPart arm = left ? model.leftArm : model.rightArm;
         float loading = anim.load(tick);
         // 서 있을 때는 팔꿈치를 살짝 든 준비 자세, 급탄 중에는 팔뚝을 안쪽으로 기울인다.
         float ready = out * (1.0F - crawl);
         turn(arm, new Quaternionf().rotationZYX(-s * 0.12F, -s * 0.1F, -0.62F - (loading >= 0.0F ? 0.35F * bump(loading, 0.0F, 0.85F) : 0.0F)), ready * 0.85F);
         float raise = anim.raise(tick, crawl) * out;
         float kick = anim.recoil(tick) * 0.45F;
         turn(arm, new Quaternionf().rotationZYX(0.0F, model.head.yRot - s * 0.06F, model.head.xRot - Mth.HALF_PI - kick), raise);
         (left ? model.leftSleeve : model.rightSleeve).copyFrom(arm);
      }
   }

   private static void turn(ModelPart part, Quaternionf goal, float weight) {
      if (weight <= 0.0F) {
         return;
      }
      Matrix3f m = new Matrix3f().rotation(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).slerp(goal, Math.min(1.0F, weight)));
      part.setRotation((float)Math.atan2(m.m12, m.m22), (float)Math.asin(Mth.clamp(-m.m02, -1.0F, 1.0F)), (float)Math.atan2(m.m01, m.m00));
   }

   void draw(ChromePen pen, Matrix4f arm, float side, float tick) {
      draw(pen, arm, side, this.out(tick), this.recoil(tick), this.load(tick), this.shells);
   }

   /** 팔 좌표(+y 가 손끝, -z 가 팔뚝 위). 접으면 팔에 붙은 얇은 판, 펴면 앞쪽 해치가 열리고 쌍총열이 솟는다. */
   static void draw(ChromePen pen, Matrix4f arm, float side, float out, float recoil, float loading, int shells) {
      Matrix4f base = new Matrix4f(arm).translate(side, 0.0F, 0.0F);
      float open = loading < 0.0F ? 0.0F : bump(loading, 0.02F, 0.82F);
      float hatch = ease(out / 0.4F);
      float sink = (1.0F - ease((out - 0.25F) / 0.4F)) * 1.4F;
      float reach = ease((out - 0.45F) / 0.55F);
      float barrel = reach * 5.0F - recoil * 1.8F - (loading < 0.0F ? 0.0F : 0.9F * bump(loading, 0.08F, 0.78F));
      pen.frame.set(base);
      // 팔을 감싸는 얇은 띠와 옆판
      pen.box(ImplantPaint.FRAME, -2.3F, 2.3F, 2.7F, 3.2F, -2.4F, 2.3F);
      pen.box(ImplantPaint.FRAME, -2.3F, 2.3F, 8.2F, 8.7F, -2.4F, 2.3F);
      // 총이 들어앉는 어두운 칸
      pen.box(ImplantPaint.FRAME, -2.1F, 2.1F, 3.0F, 8.4F, -2.35F, -1.8F);
      for (float s = -1.0F; s <= 1.0F; s += 2.0F) {
         pen.box(ImplantPaint.SHELLS, s * 2.05F, s * 2.5F, 3.1F, 8.3F, -2.45F, 2.1F);
      }
      for (int i = 0; i < Shotgun.SHELLS; i++) {
         float y = 5.9F + i * 1.1F;
         pen.box(i < shells ? ImplantPaint.LIGHTS : ImplantPaint.FRAME, side * 2.45F, side * 2.62F, y, y + 0.7F, -0.6F, 0.1F);
      }
      // 앞쪽 해치: 바깥 모서리를 축으로 활짝 열린다
      for (float s = -1.0F; s <= 1.0F; s += 2.0F) {
         pen.frame.set(base).translate(s * 2.2F, 0.0F, -2.45F).rotateY(s * hatch * 1.95F).translate(-s * 2.2F, 0.0F, 2.45F);
         pen.box(ImplantPaint.SHELLS, s * 0.05F, s * 2.1F, 5.9F, 8.2F, -2.75F, -2.4F);
      }
      // 몸통: 약실 덮개는 급탄할 때만 갈라진다
      Matrix4f gun = new Matrix4f(base).translate(0.0F, 0.0F, sink);
      pen.frame.set(gun);
      pen.box(ImplantPaint.FRAME, -1.6F, 1.6F, 3.0F, 6.9F, -2.7F, -1.9F);
      pen.box(ImplantPaint.FRAME, -1.6F, 1.6F, 2.8F, 3.4F, -3.6F, -2.6F);
      pen.box(ImplantPaint.FRAME, -1.6F, 1.6F, 6.0F, 6.8F, -3.6F, -2.6F);
      for (float s = -1.0F; s <= 1.0F; s += 2.0F) {
         pen.frame.set(gun).translate(s * 1.75F, 0.0F, -3.4F).rotateY(s * open * 1.75F).translate(-s * 1.75F, 0.0F, 3.4F);
         pen.box(ImplantPaint.SHELLS, s * 0.05F, s * 1.8F, 3.0F, 5.8F, -3.95F, -3.5F);
      }
      // 길고 가는 쌍총열과 총구 띠
      pen.frame.set(gun).translate(0.0F, barrel, 0.0F);
      for (float x = -0.68F; x <= 0.68F; x += 1.36F) {
         pen.box(ImplantPaint.BLADES, x - 0.58F, x + 0.58F, 3.5F, 8.9F, -3.45F, -2.3F);
         pen.box(ImplantPaint.FRAME, x - 0.33F, x + 0.33F, 8.85F, 9.05F, -3.2F, -2.55F);
      }
      pen.box(ImplantPaint.FRAME, -0.2F, 0.2F, 4.0F, 8.6F, -3.55F, -2.25F);
      pen.box(ImplantPaint.SHELLS, -1.45F, 1.45F, 7.5F, 8.3F, -3.75F, -2.1F);
      if (loading >= 0.0F) {
         shells(pen, gun, loading);
      }
   }

   /** 빈 탄피 두 개가 튀어 나가고, 새 탄 두 개가 안에서 올라와 앞으로 밀려 들어간다. */
   private static void shells(ChromePen pen, Matrix4f base, float t) {
      float away = Mth.clamp((t - 0.14F) / 0.28F, 0.0F, 1.0F);
      float rise = ease((t - 0.42F) / 0.14F);
      float push = ease((t - 0.58F) / 0.16F);
      for (float x = -0.68F; x <= 0.68F; x += 1.36F) {
         if (away > 0.0F && away < 1.0F) {
            pen.frame.set(base).translate(x * (1.0F + away * 4.0F), 4.6F - away * 3.0F, -3.2F - away * 7.0F + away * away * 4.0F).rotateX(away * 9.0F);
            pen.box(ImplantPaint.PLATES, -0.45F, 0.45F, -0.7F, 0.9F, -0.45F, 0.45F);
            pen.box(ImplantPaint.BLADES, -0.5F, 0.5F, -1.1F, -0.6F, -0.5F, 0.5F);
         }
         if (rise > 0.0F && push < 1.0F) {
            pen.frame.set(base).translate(x, 4.5F + push * 1.9F, -2.3F - rise * 0.7F);
            pen.box(ImplantPaint.PLATES, -0.45F, 0.45F, -0.5F, 1.1F, -0.45F, 0.45F);
            pen.box(ImplantPaint.BLADES, -0.5F, 0.5F, -1.0F, -0.4F, -0.5F, 0.5F);
         }
      }
   }

   /** 총구 화염. 빛만 더하는 붓으로 그린다. */
   void flash(ChromePen pen, Matrix4f arm, float side, float tick) {
      float power = this.flash(tick);
      if (power > 0.0F) {
         float r = 1.0F + power * 1.7F;
         for (int i = 0; i < 2; i++) {
            pen.frame.set(arm).translate(side, 14.8F + power, -2.9F).rotateX(Mth.HALF_PI).rotateZ(i * 0.78F + this.seenShot % 7L);
            pen.dot(-r, r, -r * 0.45F, r * 0.45F, 0.0F, power);
            pen.dot(-r * 0.4F, r * 0.4F, -r, r, 0.4F, power);
            pen.frame.set(arm).translate(side, 14.3F, -2.9F).rotateY(i * Mth.HALF_PI);
            pen.dot(-0.9F, 0.9F, 0.0F, 2.0F + power * 3.5F, 0.0F, power);
         }
      }
   }

   static int[] fire() {
      return new int[]{0xFFFF8A20, 0xFFFF8A20, 0xFFFF8A20, 0xFFFF8A20, 0xFFFF9A30};
   }
}
