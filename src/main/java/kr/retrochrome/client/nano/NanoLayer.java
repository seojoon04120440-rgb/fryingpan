package kr.retrochrome.client.nano;

import com.chromeware.body.BodyPart;
import com.chromeware.body.CyberLimbs;
import com.mojang.blaze3d.vertex.PoseStack;
import kr.retrochrome.Retro;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.client.nano.NanoAnim.Shape;
import kr.retrochrome.nano.Nano;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** 가슴의 코어와 핏줄, 양팔의 칼날, 맞은 자리의 방어판. */
public final class NanoLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
   public NanoLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
      super(parent);
   }

   @Override
   public void render(
      PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float amount, float tick, float age, float yaw, float pitch
   ) {
      if (player.isInvisible() || player.isSpectator() || !NanoAnim.known(player) || !Nano.active(player)) {
         return;
      }
      NanoAnim anim = NanoAnim.of(player);
      PlayerModel<AbstractClientPlayer> model = this.getParentModel();
      int overlay = OverlayTexture.NO_OVERLAY;
      int[] colors = ImplantPaint.colors(player, Retro.NANO_CORE);
      ChromePen pen = new ChromePen(stack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), light, overlay, colors);
      if (NanoAnim.shown(player)) {
         core(pen, frame(model.body), !player.getItemBySlot(EquipmentSlot.CHEST).isEmpty());
         for (HumanoidArm side : HumanoidArm.values()) {
            ModelPart arm = side == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
            // 사이버 팔은 겉에 제 부품이 있어서 핏줄을 얹지 않는다.
            if (Nano.fits(player, side) && arm.visible && player.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && !CyberLimbs.chrome(player, side == HumanoidArm.LEFT ? BodyPart.LEFT_ARM : BodyPart.RIGHT_ARM)) {
               vein(pen, arm(arm, side), side == HumanoidArm.LEFT ? 1.0F : -1.0F);
            }
         }
      }
      guard(pen, model, anim.hit(tick), anim.part(), age);
      if (anim.form(tick) > 0.0F) {
         HumanoidArm main = Nano.main(player);
         ModelPart lead = main == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
         Shape great = anim.shape(player, main, tick);
         for (HumanoidArm side : HumanoidArm.values()) {
            ModelPart arm = side == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
            if (Nano.fits(player, side) && arm.visible) {
               Shape shape = side == main ? great : anim.shape(player, side, tick);
               NanoBlade.draw(pen, arm(arm, side), anim.fold(player, side, tick), shape, side == main ? null : arm(lead, main), great, age);
            }
         }
         this.trail(stack, buffers, player, anim, colors, tick);
      }
   }

   private void trail(PoseStack stack, MultiBufferSource buffers, AbstractClientPlayer player, NanoAnim anim, int[] colors, float tick) {
      float time = anim.slash(tick);
      boolean great = anim.kind() == Nano.GREAT;
      if (time > (great ? 7.0F : 7.5F)) {
         return;
      }
      HumanoidArm side = great ? Nano.main(player) : anim.kind() == Nano.LEFT ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
      if (!Nano.fits(player, side)) {
         return;
      }
      PlayerModel<AbstractClientPlayer> model = this.getParentModel();
      ModelPart arm = side == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
      float s = side == HumanoidArm.LEFT ? 1.0F : -1.0F;
      Quaternionf look = new Quaternionf().rotationYXZ(model.head.yRot, model.head.xRot * 0.9F, 0.0F);
      ChromePen glow = new ChromePen(stack.last(), buffers.getBuffer(RenderType.eyes(ChromePen.TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, colors);
      NanoBlade.trail(glow, at -> new Matrix4f().translation(arm.x, arm.y, arm.z)
         .rotate(look.mul(great ? NanoAnim.chop(s, at) : NanoAnim.swing(s, at), new Quaternionf())).translate(s, 0.0F, 0.0F),
         time, 0.6F, great ? 3.0F : 3.8F, anim.shape(player, side, tick), colors[ImplantPaint.LIGHTS], great ? 0.24F : 0.42F);
   }

   private static Matrix4f frame(ModelPart part) {
      return new Matrix4f().translation(part.x, part.y, part.z).rotateZYX(part.zRot, part.yRot, part.xRot);
   }

   /** 팔 한가운데를 원점으로 한 좌표. */
   private static Matrix4f arm(ModelPart part, HumanoidArm side) {
      return frame(part).translate(side == HumanoidArm.LEFT ? 1.0F : -1.0F, 0.0F, 0.0F);
   }

   static void core(ChromePen pen, Matrix4f body, boolean armored) {
      pen.frame.set(body).translate(0.0F, 0.0F, armored ? -1.0F : 0.0F);
      pen.box(ImplantPaint.SHELLS, -1.75F, 1.75F, 2.25F, 5.75F, -2.5F, -1.9F);
      pen.box(ImplantPaint.FRAME, -1.2F, 1.2F, 2.8F, 5.2F, -2.7F, -2.4F);
      pen.box(ImplantPaint.LIGHTS, -0.6F, 0.6F, 3.4F, 4.6F, -2.85F, -2.6F);
      if (armored) {
         return;
      }
      for (float s = -1.0F; s <= 1.0F; s += 2.0F) {
         pen.box(ImplantPaint.FRAME, s * 1.7F, s * 3.0F, 3.0F, 3.5F, -2.2F, -1.95F);
         pen.box(ImplantPaint.FRAME, s * 2.5F, s * 3.0F, 1.5F, 3.0F, -2.2F, -1.95F);
         pen.box(ImplantPaint.FRAME, s * 2.5F, s * 4.05F, 1.0F, 1.5F, -2.2F, -1.95F);
         pen.box(ImplantPaint.FRAME, s * 1.0F, s * 1.5F, 5.7F, 7.6F, -2.2F, -1.95F);
         pen.box(ImplantPaint.FRAME, s * 1.0F, s * 2.6F, 7.5F, 8.0F, -2.2F, -1.95F);
      }
   }

   private static void vein(ChromePen pen, Matrix4f arm, float s) {
      pen.frame.set(arm);
      pen.box(ImplantPaint.FRAME, s * 1.95F, s * 2.2F, -0.5F, 6.2F, -0.25F, 0.25F);
      pen.box(ImplantPaint.FRAME, s * 1.95F, s * 2.2F, 2.0F, 2.5F, 0.25F, 1.4F);
      pen.box(ImplantPaint.FRAME, s * 1.95F, s * 2.2F, 4.0F, 4.5F, -1.4F, -0.25F);
   }

   private static void guard(ChromePen pen, PlayerModel<?> model, float time, int part, float age) {
      if (time >= 13.0F) {
         return;
      }
      Matrix4f frame = switch (part) {
         case Nano.BACK -> frame(model.body).translate(0.0F, 5.0F, 0.0F).rotateY(Mth.PI);
         case Nano.LEFT_SIDE -> frame(model.leftArm).translate(1.0F, 4.0F, 0.0F).rotateY(-Mth.HALF_PI);
         case Nano.RIGHT_SIDE -> frame(model.rightArm).translate(-1.0F, 4.0F, 0.0F).rotateY(Mth.HALF_PI);
         case Nano.HEAD -> frame(model.head).translate(0.0F, -4.0F, -2.0F);
         default -> frame(model.body).translate(0.0F, 5.0F, 0.0F);
      };
      plate(pen, frame, time, age);
   }

   /** 앞(-z)을 막는 판. 알갱이가 모여 굳고, 잠시 뒤 깨져 흩어진다. */
   static void plate(ChromePen pen, Matrix4f frame, float time, float age) {
      float z = -3.6F;
      if (time > 1.4F && time < 7.0F) {
         pen.frame.set(frame);
         float jolt = Math.max(0.0F, 1.0F - (time - 1.4F) / 2.0F) * 0.5F;
         pen.box(ImplantPaint.BLADES, -3.1F, 3.1F, -3.6F, 3.6F, z + jolt, z + 0.6F + jolt);
         pen.box(ImplantPaint.PLATES, -3.6F, -3.1F, -2.6F, 2.6F, z + 0.1F + jolt, z + 0.5F + jolt);
         pen.box(ImplantPaint.PLATES, 3.1F, 3.6F, -2.6F, 2.6F, z + 0.1F + jolt, z + 0.5F + jolt);
         float glow = 3.0F - (time - 1.4F);
         if (glow > 0.0F) {
            pen.box(ImplantPaint.LIGHTS, -glow * 0.8F, glow * 0.8F, -0.25F, 0.25F, z - 0.06F + jolt, z + jolt);
            pen.box(ImplantPaint.LIGHTS, -0.25F, 0.25F, -glow * 0.8F, glow * 0.8F, z - 0.06F + jolt, z + jolt);
         }
         return;
      }
      pen.frame.set(frame);
      float gather = NanoAnim.ease(time / 1.4F);
      float burst = Math.max(0.0F, (time - 7.0F) / 6.0F);
      for (int i = 0; i < 170; i++) {
         float a = i * 2.3999F;
         float x = Mth.frac(i * 0.61803F) * 6.4F - 3.2F;
         float y = Mth.frac(i * 0.7548F) * 7.2F - 3.6F;
         float spread = 1.0F + burst * 1.2F;
         float in = time < 1.4F ? gather : 1.0F - burst * burst;
         float half = NanoBlade.GRAIN * (time < 1.4F ? 1.0F : 1.0F - burst);
         if (half > 0.03F) {
            pen.grain(i % 5 == 0 ? ImplantPaint.PLATES : ImplantPaint.BLADES, x * spread * in, y * spread * in + burst * burst * 5.0F * Mth.sin(a), Mth.lerp(in, -1.8F, z) - burst * (1.0F - burst) * 5.0F * Mth.frac(i * 0.37F), half);
         }
      }
   }

   /** 꾸미기 화면: 칼날이 자라고 굳었다가 다시 풀린다. */
   public static void preview(PoseStack pose, MultiBufferSource buffers, int[] colors) {
      ChromePen pen = new ChromePen(
         pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, colors
      );
      float time = (System.currentTimeMillis() % 5000L) / 5000.0F;
      float form = Mth.clamp(time < 0.7F ? time / 0.18F : (0.92F - time) / 0.12F, 0.0F, 1.0F);
      float solid = Mth.clamp((form - 0.35F) / 0.65F, 0.0F, 1.0F);
      Matrix4f arm = new Matrix4f().translation(0.0F, -1.0F, 13.0F).rotateX(-Mth.HALF_PI);
      pen.frame.set(arm);
      pen.box(ImplantPaint.SHELLS, -2.0F, 2.0F, 0.0F, 9.9F, -2.0F, 2.0F);
      NanoBlade.draw(pen, arm, 0.0F, new Shape(15.0F, 1.5F, 0.34F, form, solid, (time - 0.19F) / 0.06F, 0.0F, false), null, null, time * 100.0F);
   }
}
