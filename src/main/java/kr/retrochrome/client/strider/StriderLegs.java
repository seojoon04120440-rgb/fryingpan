package kr.retrochrome.client.strider;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kr.retrochrome.RetroChrome;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 관절이 하나 더 있는 크롬 다리. 도형은 전부 코드로 만든다. */
public final class StriderLegs extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
   private static final ResourceLocation TEXTURE = RetroChrome.id("textures/entity/mantid_striders.png");
   private static final float THIGH = 8.6F;
   private static final float SHIN = 9.0F;
   private static final float SHANK = 8.4F;
   /** 서 있을 때는 피스톤이 접혀 짧고, 네 발로 달릴 때 길게 늘어난다. */
   private static final float FOLDED = 0.64F;

   /** 그림판에서 쓰는 칸: x, y, 너비, 높이. */
   private enum Tile {
      BRASS(0, 0, 16, 32), STEEL(16, 0, 16, 32), DARK(32, 0, 16, 32), BLADE(48, 0, 16, 32),
      CAP(0, 32, 16, 16), COPPER(16, 32, 16, 16), HUB(32, 32, 16, 16), GLOW(48, 32, 16, 16);

      final float u0;
      final float v0;
      final float u1;
      final float v1;

      Tile(int x, int y, int width, int height) {
         this.u0 = (x + 0.05F) / 64.0F;
         this.v0 = (y + 0.05F) / 64.0F;
         this.u1 = (x + width - 0.05F) / 64.0F;
         this.v1 = (y + height - 0.05F) / 64.0F;
      }
   }

   private static final class Pen {
      final PoseStack.Pose pose;
      final VertexConsumer out;
      final int light;
      final int overlay;
      final Matrix4f frame = new Matrix4f();
      private final Vector3f edge = new Vector3f();
      private final Vector3f other = new Vector3f();

      Pen(PoseStack.Pose pose, VertexConsumer out, int light, int overlay) {
         this.pose = pose;
         this.out = out;
         this.light = light;
         this.overlay = overlay;
      }

      /** from 에서 to 로 +y 가 향하고, +z 가 관절이 튀어나온 쪽을 보는 좌표. 길이를 돌려준다. */
      float along(Vector3f from, Vector3f to, Vector3f bulge) {
         Vector3f y = new Vector3f(to).sub(from);
         float length = Math.max(0.01F, y.length());
         y.div(length);
         Vector3f z = new Vector3f(bulge).fma(-bulge.dot(y), y);
         if (z.lengthSquared() < 1.0E-5F) {
            z.set(0.0F, 0.0F, -1.0F).fma(y.z, y);
         }
         z.normalize();
         Vector3f x = new Vector3f(y).cross(z);
         this.frame.set(x.x, x.y, x.z, 0.0F, y.x, y.y, y.z, 0.0F, z.x, z.y, z.z, 0.0F, from.x, from.y, from.z, 1.0F);
         return length;
      }

      private void face(Tile tile, Vector3f a, Vector3f b, Vector3f c, Vector3f d) {
         Vector3f normal = b.sub(a, this.edge).cross(d.sub(a, this.other), new Vector3f());
         if (normal.lengthSquared() < 1.0E-8F) {
            c.sub(b, this.edge).cross(d.sub(c, this.other), normal);
         }
         normal.normalize();
         this.frame.transformDirection(normal);
         int bright = tile == Tile.GLOW ? LightTexture.FULL_BRIGHT : this.light;
         this.vertex(a, tile.u0, tile.v0, normal, bright);
         this.vertex(b, tile.u1, tile.v0, normal, bright);
         this.vertex(c, tile.u1, tile.v1, normal, bright);
         this.vertex(d, tile.u0, tile.v1, normal, bright);
      }

      private void vertex(Vector3f point, float u, float v, Vector3f normal, int bright) {
         Vector3f at = this.frame.transformPosition(point, new Vector3f()).div(16.0F);
         this.out.addVertex(this.pose, at.x, at.y, at.z).setColor(-1).setUv(u, v).setOverlay(this.overlay).setLight(bright)
            .setNormal(this.pose, normal.x, normal.y, normal.z);
      }

      /** 위(y0)와 아래(y1)의 굵기와 중심이 다른 네모 기둥. */
      void bar(Tile side, Tile end, float y0, float x0, float z0, float hx0, float hz0, float y1, float x1, float z1, float hx1, float hz1) {
         Vector3f a = new Vector3f(x0 - hx0, y0, z0 - hz0);
         Vector3f b = new Vector3f(x0 + hx0, y0, z0 - hz0);
         Vector3f c = new Vector3f(x0 + hx0, y0, z0 + hz0);
         Vector3f d = new Vector3f(x0 - hx0, y0, z0 + hz0);
         Vector3f e = new Vector3f(x1 - hx1, y1, z1 - hz1);
         Vector3f f = new Vector3f(x1 + hx1, y1, z1 - hz1);
         Vector3f g = new Vector3f(x1 + hx1, y1, z1 + hz1);
         Vector3f h = new Vector3f(x1 - hx1, y1, z1 + hz1);
         this.face(side, b, a, e, f);
         this.face(side, d, c, g, h);
         this.face(side, c, b, f, g);
         this.face(side, a, d, h, e);
         this.face(end, a, b, c, d);
         this.face(end, h, g, f, e);
      }

      void bar(Tile side, float y0, float y1, float x, float z, float hx, float hz) {
         this.bar(side, Tile.CAP, y0, x, z, hx, hz, y1, x, z, hx, hz);
      }

      /** x 축을 따라 누운 팔각 원판. */
      void drum(Tile rim, Tile lid, float x, float y, float z, float radius, float half) {
         Vector3f[] left = new Vector3f[8];
         Vector3f[] right = new Vector3f[8];
         for (int i = 0; i < 8; i++) {
            float angle = (i + 0.5F) * Mth.HALF_PI / 2.0F;
            left[i] = new Vector3f(x - half, y + Mth.sin(angle) * radius, z + Mth.cos(angle) * radius);
            right[i] = new Vector3f(x + half, left[i].y, left[i].z);
         }
         for (int i = 0; i < 8; i++) {
            this.face(rim, left[i], right[i], right[(i + 1) % 8], left[(i + 1) % 8]);
         }
         this.lid(lid, left, y, z, radius, -1.0F);
         this.lid(lid, right, y, z, radius, 1.0F);
      }

      private void lid(Tile tile, Vector3f[] ring, float y, float z, float radius, float side) {
         Vector3f normal = this.frame.transformDirection(new Vector3f(side, 0.0F, 0.0F));
         for (int i = 0; i < 6; i += 2) {
            for (Vector3f point : new Vector3f[]{ring[0], ring[i + 1], ring[i + 2], ring[Math.min(7, i + 3)]}) {
               float u = (point.z - z) / radius * 0.5F + 0.5F;
               float v = (point.y - y) / radius * 0.5F + 0.5F;
               this.vertex(point, Mth.lerp(u, tile.u0, tile.u1), Mth.lerp(v, tile.v0, tile.v1), normal, this.light);
            }
         }
      }
   }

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
      boolean blades = StrideAnim.blades && StrideAnim.shown > 0.2F;
      if (!legs && !blades) {
         return;
      }
      Pen pen = new Pen(stack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, LivingEntityRenderer.getOverlayCoords(player, 0.0F));
      if (legs) {
         belt(pen, this.getParentModel().body);
         draw(pen, StrideAnim.LEFT, 1.0F);
         draw(pen, StrideAnim.RIGHT, -1.0F);
      }
      if (blades) {
         claw(pen, this.getParentModel().leftArm, 1.0F, StrideAnim.shown);
         claw(pen, this.getParentModel().rightArm, -1.0F, StrideAnim.shown);
      }
   }

   /** 몸통 아래를 감싸 다리와 이어 주는 골반 장치. */
   private static void belt(Pen pen, ModelPart body) {
      pen.frame.translation(body.x, body.y, body.z).rotateZYX(body.zRot, body.yRot, body.xRot);
      pen.bar(Tile.BRASS, Tile.CAP, 10.4F, 0.0F, 0.0F, 4.4F, 2.4F, 11.6F, 0.0F, 0.0F, 4.4F, 2.4F);
      pen.bar(Tile.DARK, Tile.CAP, 11.6F, 0.0F, 0.0F, 4.1F, 2.2F, 12.9F, 0.0F, 0.0F, 3.4F, 1.8F);
      pen.bar(Tile.COPPER, 10.2F, 12.4F, 0.0F, -2.2F, 0.9F, 0.45F);
      pen.bar(Tile.GLOW, Tile.GLOW, 10.8F, 0.0F, -2.7F, 0.4F, 0.08F, 11.7F, 0.0F, -2.7F, 0.4F, 0.08F);
   }

   private static void draw(Pen pen, StrideAnim.Leg leg, float side) {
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
   private static void claw(Pen pen, ModelPart arm, float side, float grow) {
      pen.frame.translation(arm.x, arm.y, arm.z).rotateZYX(arm.zRot, arm.yRot, arm.xRot).translate(side, 0.0F, 0.0F);
      float tip = 9.0F + 5.5F * grow;
      pen.bar(Tile.BRASS, Tile.CAP, 5.0F, side * 2.1F, 0.0F, 0.35F, 1.3F, 9.0F, side * 2.0F, 0.0F, 0.35F, 1.1F);
      pen.bar(Tile.BLADE, Tile.CAP, 7.0F, side * 1.6F, 0.0F, 0.3F, 1.35F, Mth.lerp(0.55F, 7.0F, tip), side * 0.9F, 0.5F, 0.25F, 1.1F);
      pen.bar(Tile.BLADE, Tile.CAP, Mth.lerp(0.55F, 7.0F, tip), side * 0.9F, 0.5F, 0.25F, 1.1F, tip, side * 0.2F, -0.4F, 0.05F, 0.08F);
   }
}
