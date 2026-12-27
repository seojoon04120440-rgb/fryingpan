package kr.retrochrome.client.strider;

import com.mojang.blaze3d.vertex.PoseStack;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ChromePen.Tile;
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
      ChromePen pen = new ChromePen(stack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), light, LivingEntityRenderer.getOverlayCoords(player, 0.0F));
      if (legs) {
         ChromePen.belt(pen, this.getParentModel().body);
         draw(pen, StrideAnim.LEFT, 1.0F);
         draw(pen, StrideAnim.RIGHT, -1.0F);
      }
      if (blades) {
         claw(pen, this.getParentModel().leftArm, 1.0F, StrideAnim.shown);
         claw(pen, this.getParentModel().rightArm, -1.0F, StrideAnim.shown);
      }
   }

   private static void draw(ChromePen pen, StrideAnim.Leg leg, float side) {
      float size = Mth.lerp(StrideAnim.shown, FOLDED, 0.84F);
      float shank = SHANK * Mth.lerp(StrideAnim.shown, 0.76F, 0.9F);
      Vector3f hock = new Vector3f(leg.shank).mul(shank).add(leg.foot);
      Vector3f knee = knee(leg.hip, hock, leg.pole, THIGH * size, SHIN * size);
      Vector3f bulge = new Vector3f(knee).sub(new Vector3f(leg.hip).lerp(hock, 0.5F));
      if (bulge.lengthSquared() < 0.05F) {
         bulge.set(leg.pole);
      }
      // 바깥쪽이 항상 같은 모양이 되도록 x 부호를 맞춘다.
      float length = pen.along(leg.hip, knee, bulge);
      float out = Math.signum(pen.frame.m00()) == side ? 1.0F : -1.0F;
      float s = length / THIGH;
      pen.drum(Tile.BRASS, Tile.HUB, 0.0F, 0.2F, 0.0F, 2.1F, 1.95F);
      pen.bar(Tile.DARK, Tile.CAP, 0.6F, 0.0F, 0.0F, 1.55F, 1.6F, 8.6F * s, 0.0F, 0.0F, 0.95F, 1.0F);
      pen.bar(Tile.BRASS, Tile.CAP, 1.0F, 0.0F, 1.15F, 1.8F, 0.95F, 7.2F * s, 0.0F, 0.9F, 1.15F, 0.65F);
      pen.bar(Tile.STEEL, Tile.CAP, 1.8F, out * 1.75F, 0.0F, 0.3F, 1.4F, 6.2F * s, out * 1.2F, 0.0F, 0.25F, 0.65F);
      pen.bar(Tile.GLOW, Tile.GLOW, 2.6F * s, out * 1.98F, 0.0F, 0.12F, 0.28F, 5.2F * s, out * 1.52F, 0.0F, 0.1F, 0.2F);
      pen.bar(Tile.COPPER, 1.6F * s, 4.6F * s, 0.0F, -1.65F, 0.7F, 0.5F);
      pen.bar(Tile.STEEL, 4.6F * s, 7.8F * s, 0.0F, -1.15F, 0.25F, 0.25F);

      length = pen.along(knee, hock, bulge);
      out = Math.signum(pen.frame.m00()) == side ? 1.0F : -1.0F;
      s = length / SHIN;
      pen.drum(Tile.COPPER, Tile.HUB, 0.0F, 0.0F, 0.0F, 1.5F, 1.5F);
      // 무릎 가시
      pen.bar(Tile.BRASS, Tile.CAP, 1.6F, 0.0F, 0.9F, 0.75F, 0.55F, -1.0F, 0.0F, 1.5F, 0.5F, 0.4F);
      pen.bar(Tile.BLADE, Tile.CAP, -1.0F, 0.0F, 1.5F, 0.35F, 0.4F, -1.7F, 0.0F, 1.6F, 0.12F, 0.12F);
      pen.bar(Tile.DARK, Tile.CAP, 0.8F, 0.0F, 0.0F, 0.95F, 1.0F, 9.0F * s, 0.0F, 0.0F, 0.6F, 0.7F);
      pen.bar(Tile.BRASS, Tile.CAP, 1.4F, 0.0F, 0.6F, 1.3F, 0.85F, 5.6F * s, 0.0F, 0.5F, 0.85F, 0.6F);
      pen.bar(Tile.STEEL, Tile.CAP, 5.0F * s, 0.0F, 0.4F, 0.5F, 0.4F, 8.2F * s, 0.0F, 0.25F, 0.5F, 0.4F);
      pen.bar(Tile.COPPER, 1.4F * s, 4.0F * s, 0.0F, -1.05F, 0.42F, 0.42F);
      pen.bar(Tile.STEEL, 4.0F * s, 8.4F * s, 0.0F, -0.85F, 0.2F, 0.2F);

      // 뒤꿈치에서 발끝까지는 휘어진 칼날이다.
      s = pen.along(hock, leg.foot, new Vector3f(leg.shank).mul(-1.0F).sub(new Vector3f(hock).sub(knee).normalize()).negate()) / SHANK;
      pen.drum(Tile.BRASS, Tile.HUB, 0.0F, 0.0F, 0.0F, 1.15F, 1.1F);
      pen.bar(Tile.BLADE, Tile.CAP, 0.4F, 0.0F, 0.9F, 0.35F, 0.35F, -1.3F, 0.0F, 1.4F, 0.08F, 0.08F);
      pen.bar(Tile.BRASS, Tile.CAP, 0.6F, 0.0F, 0.0F, 0.7F, 0.95F, 3.0F * s, 0.0F, -0.1F, 0.55F, 0.85F);
      pen.bar(Tile.BLADE, Tile.CAP, 2.6F * s, 0.0F, -0.1F, 0.3F, 1.0F, 5.0F * s, 0.0F, -0.35F, 0.26F, 0.95F);
      pen.bar(Tile.BLADE, Tile.CAP, 5.0F * s, 0.0F, -0.35F, 0.26F, 0.95F, 7.0F * s, 0.0F, -0.25F, 0.2F, 0.65F);
      pen.bar(Tile.BLADE, Tile.CAP, 7.0F * s, 0.0F, -0.25F, 0.2F, 0.65F, SHANK * s, 0.0F, 0.1F, 0.05F, 0.08F);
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
      float tip = 9.0F + 5.5F * grow;
      pen.bar(Tile.BRASS, Tile.CAP, 5.0F, side * 2.1F, 0.0F, 0.35F, 1.3F, 9.0F, side * 2.0F, 0.0F, 0.35F, 1.1F);
      pen.bar(Tile.BLADE, Tile.CAP, 7.0F, side * 1.6F, 0.0F, 0.3F, 1.35F, Mth.lerp(0.55F, 7.0F, tip), side * 0.9F, 0.5F, 0.25F, 1.1F);
      pen.bar(Tile.BLADE, Tile.CAP, Mth.lerp(0.55F, 7.0F, tip), side * 0.9F, 0.5F, 0.25F, 1.1F, tip, side * 0.2F, -0.4F, 0.05F, 0.08F);
   }
}
