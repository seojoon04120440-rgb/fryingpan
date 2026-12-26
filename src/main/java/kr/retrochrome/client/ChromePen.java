package kr.retrochrome.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kr.retrochrome.RetroChrome;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 황동과 강철 부품을 코드로 그리는 도구. 길이 16 = 1블록. */
public final class ChromePen {
   public static final ResourceLocation TEXTURE = RetroChrome.id("textures/entity/mantid_striders.png");

   /** 그림판에서 쓰는 칸: x, y, 너비, 높이. */
   public enum Tile {
      BRASS(0, 0, 16, 32), STEEL(16, 0, 16, 32), DARK(32, 0, 16, 32), BLADE(48, 0, 16, 32),
      CAP(0, 32, 16, 16), COPPER(16, 32, 16, 16), HUB(32, 32, 16, 16), GLOW(48, 32, 16, 16), VENOM(0, 48, 16, 16);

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

   final PoseStack.Pose pose;
   final VertexConsumer out;
   final int light;
   final int overlay;
   public final Matrix4f frame = new Matrix4f();
   private final Vector3f edge = new Vector3f();
   private final Vector3f other = new Vector3f();

   public ChromePen(PoseStack.Pose pose, VertexConsumer out, int light, int overlay) {
      this.pose = pose;
      this.out = out;
      this.light = light;
      this.overlay = overlay;
   }

   /** from 에서 to 로 +y 가 향하고, +z 가 관절이 튀어나온 쪽을 보는 좌표. 길이를 돌려준다. */
   public float along(Vector3f from, Vector3f to, Vector3f bulge) {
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
      int bright = tile == Tile.GLOW || tile == Tile.VENOM ? LightTexture.FULL_BRIGHT : this.light;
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
   public void bar(Tile side, Tile end, float y0, float x0, float z0, float hx0, float hz0, float y1, float x1, float z1, float hx1, float hz1) {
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

   public void bar(Tile side, float y0, float y1, float x, float z, float hx, float hz) {
      this.bar(side, Tile.CAP, y0, x, z, hx, hz, y1, x, z, hx, hz);
   }

   /** x 축을 따라 누운 팔각 원판. */
   public void drum(Tile rim, Tile lid, float x, float y, float z, float radius, float half) {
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

   /** 몸통 아래를 감싸 다리와 이어 주는 골반 장치. */
   public static void belt(ChromePen pen, ModelPart body) {
      pen.frame.translation(body.x, body.y, body.z).rotateZYX(body.zRot, body.yRot, body.xRot);
      pen.bar(Tile.BRASS, Tile.CAP, 10.4F, 0.0F, 0.0F, 4.4F, 2.4F, 11.6F, 0.0F, 0.0F, 4.4F, 2.4F);
      pen.bar(Tile.DARK, Tile.CAP, 11.6F, 0.0F, 0.0F, 4.1F, 2.2F, 12.9F, 0.0F, 0.0F, 3.4F, 1.8F);
      pen.bar(Tile.COPPER, 10.2F, 12.4F, 0.0F, -2.2F, 0.9F, 0.45F);
      pen.bar(Tile.GLOW, Tile.GLOW, 10.8F, 0.0F, -2.7F, 0.4F, 0.08F, 11.7F, 0.0F, -2.7F, 0.4F, 0.08F);
   }
}
