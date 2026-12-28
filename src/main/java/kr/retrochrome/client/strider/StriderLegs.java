package kr.retrochrome.client.strider;

import com.mojang.blaze3d.vertex.PoseStack;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.Retro;
import com.chromeware.mantis.MantisImplant;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** 관절이 하나 더 있는 크롬 다리. 도형은 전부 코드로 만든다. */
public final class StriderLegs extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
   private static final float THIGH = 8.6F;
   private static final float SHIN = 9.0F;
   private static final float SHANK = 8.4F;
   /** 서 있을 때는 피스톤이 접혀 짧고, 네 발로 달릴 때 길게 늘어난다. */
   private static final float FOLDED = 0.64F;

   public StriderLegs(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
      super(parent);
   }

   @Override
   public void render(
      PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float amount, float tick, float age, float yaw, float pitch
   ) {
      if (player.isInvisible() || player.isSpectator()) {
         return;
      }
      boolean legs = StrideAnim.wears(player);
      boolean blades = StrideAnim.blades && StrideAnim.claws && StrideAnim.shown > 0.2F;
      if (!legs && !blades) {
         return;
      }
      ChromePen pen = new ChromePen(stack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), light, LivingEntityRenderer.getOverlayCoords(player, 0.0F),
         ImplantPaint.colors(player, Retro.MANTID_STRIDERS));
      if (legs) {
         ChromePen.belt(pen, this.getParentModel().body);
         draw(pen, StrideAnim.LEFT, 1.0F, StrideAnim.shown);
         draw(pen, StrideAnim.RIGHT, -1.0F, StrideAnim.shown);
      }
      if (blades) {
         if (MantisImplant.installed(player, HumanoidArm.LEFT)) {
            claw(pen, this.getParentModel().leftArm, 1.0F, StrideAnim.shown);
         }
         if (MantisImplant.installed(player, HumanoidArm.RIGHT)) {
            claw(pen, this.getParentModel().rightArm, -1.0F, StrideAnim.shown);
         }
      }
   }

   private static void draw(ChromePen pen, StrideAnim.Leg leg, float side, float grow) {
      float size = Mth.lerp(grow, FOLDED, 0.84F);
      float shank = SHANK * Mth.lerp(grow, 0.76F, 0.9F);
      Vector3f hock = new Vector3f(leg.shank).mul(shank).add(leg.foot);
      Vector3f knee = knee(leg.hip, hock, leg.pole, THIGH * size, SHIN * size);
      Vector3f bulge = new Vector3f(knee).sub(new Vector3f(leg.hip).lerp(hock, 0.5F));
      if (bulge.lengthSquared() < 0.05F) {
         bulge.set(leg.pole);
      }
      // 검은 뼈대 위에 네모난 덮개. 다리가 늘어나면 덮개 사이로 뼈대가 드러난다.
      float length = pen.along(leg.hip, knee, bulge);
      float out = Math.signum(pen.frame.m00()) == side ? 1.0F : -1.0F;
      pen.box(ImplantPaint.FRAME, -1.6F, 1.6F, -1.4F, 1.4F, -1.5F, 1.5F);
      pen.box(ImplantPaint.FRAME, -1.4F, 1.4F, 1.0F, length, -1.4F, 1.4F);
      pen.box(ImplantPaint.SHELLS, -2.0F, 2.0F, 0.6F, Math.min(length - 1.5F, 5.0F), -1.7F, 2.0F);
      pen.box(ImplantPaint.LIGHTS, out * 1.9F, out * 2.2F, 1.6F, 3.4F, -0.4F, 0.6F);

      length = pen.along(knee, hock, bulge);
      pen.box(ImplantPaint.FRAME, -1.6F, 1.6F, -1.4F, 1.4F, -1.4F, 1.4F);
      pen.box(ImplantPaint.SHELLS, -1.5F, 1.5F, -1.3F, 1.2F, 1.3F, 2.2F);
      pen.box(ImplantPaint.FRAME, -1.1F, 1.1F, 1.0F, length, -1.1F, 1.1F);
      pen.box(ImplantPaint.SHELLS, -1.6F, 1.6F, 1.9F, Math.min(length - 1.2F, 5.8F), -1.3F, 1.6F);

      // 뒤꿈치에서 발끝까지는 곧은 칼날이다.
      length = pen.along(hock, leg.foot, new Vector3f(leg.shank).mul(-1.0F).sub(new Vector3f(hock).sub(knee).normalize()).negate());
      pen.box(ImplantPaint.FRAME, -1.2F, 1.2F, -1.2F, 1.2F, -1.2F, 1.2F);
      pen.box(ImplantPaint.SHELLS, -1.1F, 1.1F, 0.9F, 2.9F, -1.4F, 1.4F);
      blade(pen, 0.0F, 2.6F, length, 1.0F);
   }

   /** 앞쪽은 날, 뒤쪽은 검은 등. 끝은 비스듬히 잘려 있다. */
   private static void blade(ChromePen pen, float x, float from, float to, float back) {
      pen.box(ImplantPaint.BLADES, x - 0.5F, x + 0.5F, from, to - 1.7F, -1.0F, 0.6F);
      pen.bar(ImplantPaint.BLADES, to - 1.7F, x, -0.2F, 0.5F, 0.8F, to + 0.1F, x, -0.85F, 0.5F, 0.1F);
      pen.box(ImplantPaint.FRAME, x - 0.4F, x + 0.4F, from, to - 1.9F, 0.5F, 0.5F + 0.6F * back);
   }

   /** 꾸미기 화면에 보여 줄 서 있는 다리. */
   public static void preview(ChromePen pen) {
      pen.frame.translation(0.0F, -18.5F, 0.0F);
      pen.waist();
      for (float side = -1.0F; side <= 1.0F; side += 2.0F) {
         StrideAnim.Leg leg = new StrideAnim.Leg();
         leg.hip.set(side * 1.9F, -6.1F, 0.0F);
         leg.foot.set(side * 2.3F, 7.5F, -1.6F);
         leg.shank.set(side * 0.1F, -0.9F, 0.42F).normalize();
         leg.pole.set(side * 0.1F, 0.0F, -1.0F);
         draw(pen, leg, side, 0.0F);
      }
   }

   private static Vector3f knee(Vector3f hip, Vector3f hock, Vector3f pole, float thigh, float shin) {
      Vector3f way = new Vector3f(hock).sub(hip);
      float distance = Mth.clamp(way.length(), 0.6F, thigh + shin - 0.05F);
      way.normalize();
      float along = (thigh * thigh - shin * shin + distance * distance) / (2.0F * distance);
      float height = Mth.sqrt(Math.max(0.0F, thigh * thigh - along * along));
      Vector3f bend = new Vector3f(pole).fma(-pole.dot(way), way);
      if (bend.lengthSquared() < 1.0E-5F) {
         bend.set(0.0F, 0.0F, -1.0F);
      }
      return new Vector3f(hip).fma(along, way).fma(height, bend.normalize());
   }

   /** 맨티스 블레이드가 있으면 앞발도 칼날이 된다. */
   private static void claw(ChromePen pen, ModelPart arm, float side, float grow) {
      pen.frame.translation(arm.x, arm.y, arm.z).rotateZYX(arm.zRot, arm.yRot, arm.xRot).translate(side, 0.0F, 0.0F);
      pen.box(ImplantPaint.SHELLS, side * 1.9F, side * 2.9F, 4.5F, 8.5F, -1.5F, 1.5F);
      blade(pen, side * 2.4F, 7.0F, 9.0F + 5.5F * grow, 0.8F);
   }
}
