package kr.retrochrome.client.jaw;

import com.chromeware.cyberware.ImplantDisplay;
import java.util.Map;
import java.util.WeakHashMap;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.jaw.Hologram;
import kr.retrochrome.jaw.Jaw;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 턱의 움직임과 모양. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class JawAnim {
   private static final Map<Player, JawAnim> ALL = new WeakHashMap<>();
   private long seen;
   private int age = 100;
   private int action;
   private ItemStack food = ItemStack.EMPTY;

   public static boolean wears(LivingEntity entity) {
      return entity instanceof Player player && Retro.HOLO_MANDIBLES.installed(player) && !ImplantDisplay.hidden(player, Retro.HOLO_MANDIBLES.id);
   }

   static JawAnim of(Player player) {
      return ALL.computeIfAbsent(player, key -> new JawAnim());
   }

   public static void forget() {
      ALL.clear();
   }

   @SubscribeEvent
   public static void tick(PlayerTickEvent.Post event) {
      if (event.getEntity() instanceof AbstractClientPlayer player && player.level().isClientSide()) {
         Jaw.Look look = Jaw.look(player);
         JawAnim anim = look.time() == 0L ? ALL.get(player) : of(player);
         if (anim == null) {
            return;
         }
         anim.age++;
         if (look.time() != anim.seen) {
            anim.seen = look.time();
            if (Math.abs(player.level().getGameTime() - look.time()) < 20L) {
               anim.age = 0;
               anim.action = look.action();
               anim.food = look.food();
            }
         }
      }
   }

   /** 집게가 나온 정도. */
   float reach(float tick) {
      float at = this.age + tick;
      return this.action == Jaw.EAT
         ? ease(at / 3.0F) * (1.0F - ease((at - 13.0F) / 3.5F))
         : this.action == Jaw.BITE ? ease(at / 2.0F) * (1.0F - ease((at - 10.0F) / 4.0F)) : 0.0F;
   }

   /** 집게가 벌어진 정도. */
   float gape(float tick) {
      float at = this.age + tick;
      if (this.action == Jaw.EAT) {
         return at < Jaw.CHEW_TICKS ? ease(at / 3.0F) * (1.0F - ease((at - 5.0F) / 2.0F)) : Math.abs(Mth.sin((at - Jaw.CHEW_TICKS) * 0.9F)) * 0.3F * (1.0F - ease((at - 12.0F) / 2.0F));
      }
      return this.action == Jaw.BITE ? ease(at / 2.0F) * (1.0F - ease((at - Jaw.SNAP_TICKS + 0.9F) / 0.9F)) : 0.0F;
   }

   /** 집게 사이에 보일 음식. 다 먹었으면 빈손. */
   ItemStack food(float tick) {
      return this.action == Jaw.EAT && this.age + tick < Jaw.CHEW_TICKS + 1.5F ? this.food : ItemStack.EMPTY;
   }

   /** 물 때는 집게가 더 크게 뻗는다. */
   float size() {
      return this.action == Jaw.BITE ? 1.35F : 1.0F;
   }

   float lift(float tick) {
      return ease((this.age + tick - 1.0F) / 5.0F);
   }

   private static float ease(float value) {
      float t = Mth.clamp(value, 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   /** 머리 좌표(목이 0, 위가 -y, 앞이 -z)에 얼굴 아래판과 집게를 그린다. */
   static void draw(ChromePen pen, Matrix4f head, float reach, float gape, float size) {
      pen.frame.set(head);
      pen.box(ImplantPaint.FRAME, -3.4F, 3.4F, -3.0F, 0.1F, -4.2F, -3.7F);
      for (float side = -1.0F; side <= 1.0F; side += 2.0F) {
         // 가운데서 갈라져 문처럼 열리는 판
         pen.frame.set(head).translate(side * 4.1F, 0.0F, -0.8F).rotateY(-side * reach * 0.5F).translate(-side * 4.1F, 0.0F, 0.8F);
         pen.box(ImplantPaint.FRAME, side * 0.04F, side * 4.1F, -3.5F, 0.1F, -4.7F, -4.05F);
         pen.box(ImplantPaint.SHELLS, side * 0.5F, side * 4.2F, -0.1F, 0.7F, -4.95F, -3.6F);
         pen.box(ImplantPaint.SHELLS, side * 3.95F, side * 4.4F, -3.3F, 0.5F, -4.6F, -1.4F);
         pen.box(ImplantPaint.SHELLS, side * 2.7F, side * 4.2F, -3.8F, -3.2F, -4.9F, -4.0F);
         pen.frame.set(head);
         pen.box(ImplantPaint.FRAME, side * 3.9F, side * 4.3F, -2.4F, -0.4F, -1.5F, 0.3F);
         if (reach > 0.03F) {
            mandible(pen, head, new Vector3f(side * 3.6F, -1.0F, -2.3F), side, reach, gape, size, 0.45F, 0.68F);
         }
      }
   }

   /** 스스로 빛나는 입가의 그림. 판이 열리면 앞으로 떠오른다. */
   static void glow(ChromePen pen, Matrix4f head, float reach, Hologram hologram, int mood, float time) {
      pen.frame.set(head);
      float out = -5.0F - reach * 1.4F;
      float flicker = 0.94F + 0.06F * Mth.sin(time * 0.9F) + (Mth.sin(time * 0.31F) > 0.985F ? -0.35F : 0.0F);
      hologram(pen, hologram, mood, out, flicker, Mth.sin(time * 0.13F) > 0.992F ? 0.35F : 0.0F);
   }

   private static void hologram(ChromePen pen, Hologram hologram, int mood, float z, float strength, float shift) {
      for (int y = 0; y < Hologram.HEIGHT; y++) {
         for (int x = 0; x < Hologram.WIDTH; x++) {
            if (hologram.lit(mood, x, y)) {
               // 보는 사람 쪽에서 그림이 그린 그대로 보이게 좌우를 맞춘다. 앞에서 보면 +x 가 오른쪽이다.
               float left = (x - 8) * 0.46F + (y % 2 == 0 ? shift : 0.0F);
               float top = -3.17F + y * 0.385F;
               pen.dot(left + 0.025F, left + 0.435F, top + 0.02F, top + 0.365F, z, strength);
            }
         }
      }
   }

   /** hinge 에서 앞으로 뻗어 안쪽으로 휘는 집게 하나. spread 는 벌어지는 각도, bend 는 다물 때 휘는 각도. */
   static void mandible(ChromePen pen, Matrix4f head, Vector3f hinge, float side, float reach, float gape, float size, float spread, float bend) {
      float out = Mth.lerp(gape, -0.12F, spread);
      float in = out - Mth.lerp(gape, bend, 0.45F) * reach;
      Vector3f elbow = new Vector3f(side * Mth.sin(out), 0.04F, -Mth.cos(out)).mul(Mth.lerp(reach, 1.4F, 4.9F) * size).add(hinge);
      Vector3f tip = new Vector3f(side * Mth.sin(in), 0.05F, -Mth.cos(in)).mul(Mth.lerp(reach, 1.0F, 4.8F) * size).add(elbow);
      Vector3f outward = head.transformDirection(new Vector3f(side, 0.0F, 0.0F));
      Vector3f a = head.transformPosition(new Vector3f(hinge));
      Vector3f b = head.transformPosition(new Vector3f(elbow));
      Vector3f c = head.transformPosition(tip);
      float length = pen.along(a, b, outward);
      pen.box(ImplantPaint.FRAME, -0.4F, 0.4F, 0.0F, length, -0.4F, 0.4F);
      pen.box(ImplantPaint.SHELLS, -0.7F, 0.7F, Math.min(0.6F, length * 0.3F), length - 0.5F, -0.4F, 0.75F);
      length = pen.along(b, c, outward);
      pen.box(ImplantPaint.FRAME, -0.75F, 0.75F, -0.7F, 0.7F, -0.65F, 0.65F);
      pen.bar(ImplantPaint.BLADES, 0.5F, 0.0F, 0.0F, 0.45F, 0.7F, length * 0.6F, 0.0F, 0.1F, 0.38F, 0.5F);
      pen.bar(ImplantPaint.BLADES, length * 0.6F, 0.0F, 0.1F, 0.38F, 0.5F, length, 0.0F, -0.35F, 0.06F, 0.08F);
      pen.box(ImplantPaint.BLADES, -0.25F, 0.25F, length * 0.25F, length * 0.4F, -1.15F, -0.5F);
      pen.box(ImplantPaint.BLADES, -0.25F, 0.25F, length * 0.5F, length * 0.62F, -0.95F, -0.35F);
   }
}
