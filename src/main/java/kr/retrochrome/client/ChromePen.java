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
   public static final ResourceLocation TEXTURE = RetroChrome.id("textures/entity/chrome.png");

   /** 무늬 칸은 1x1 부터 10x10 까지 있고, 면의 크기에 맞는 칸을 골라 스킨과 같은 도트 크기로 칠한다. */
   private static final int LARGEST = 10;
   private static final int[] START = new int[LARGEST + 1];

   static {
      for (int i = 2; i <= LARGEST; i++) {
         START[i] = START[i - 1] + i - 1;
      }
   }

   final PoseStack.Pose pose;
   final VertexConsumer out;
   final int light;
   final int overlay;
   private final int[] colors;
   private int color;
   private int bright;
   public final Matrix4f frame = new Matrix4f();
   private final Vector3f edge = new Vector3f();
   private final Vector3f other = new Vector3f();

   public ChromePen(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, int[] colors) {
      this.pose = pose;
      this.out = out;
      this.light = light;
      this.overlay = overlay;
      this.colors = colors;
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

   /** 같은 색으로 다른 곳에 그리는 붓. */
   public ChromePen with(PoseStack.Pose pose, VertexConsumer out) {
      return new ChromePen(pose, out, this.light, this.overlay, this.colors);
   }

   private void use(int part) {
      this.color = this.colors[part];
      this.bright = part == ImplantPaint.LIGHTS ? LightTexture.FULL_BRIGHT : this.light;
   }

   private static int cells(float size) {
      return Mth.clamp(Math.round(size), 1, LARGEST);
   }

   private void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d) {
      Vector3f normal = b.sub(a, this.edge).cross(d.sub(a, this.other), new Vector3f());
      if (normal.lengthSquared() < 1.0E-8F) {
         c.sub(b, this.edge).cross(d.sub(c, this.other), normal);
      }
      normal.normalize();
      this.frame.transformDirection(normal);
      int w = cells((a.distance(b) + c.distance(d)) * 0.5F);
      int h = cells((b.distance(c) + d.distance(a)) * 0.5F);
      float u0 = (START[w] + 0.02F) / 64.0F;
      float v0 = (START[h] + 0.02F) / 64.0F;
      float u1 = (START[w] + w - 0.02F) / 64.0F;
      float v1 = (START[h] + h - 0.02F) / 64.0F;
      this.vertex(a, u0, v0, normal);
      this.vertex(b, u1, v0, normal);
      this.vertex(c, u1, v1, normal);
      this.vertex(d, u0, v1, normal);
   }

   private void vertex(Vector3f point, float u, float v, Vector3f normal) {
      Vector3f at = this.frame.transformPosition(point, new Vector3f()).div(16.0F);
      this.out.addVertex(this.pose, at.x, at.y, at.z).setColor(this.color).setUv(u, v).setOverlay(this.overlay).setLight(this.bright)
         .setNormal(this.pose, normal.x, normal.y, normal.z);
   }

   /** 네모 상자. */
   public void box(int part, float x0, float x1, float y0, float y1, float z0, float z1) {
      float x = (x0 + x1) * 0.5F;
      float z = (z0 + z1) * 0.5F;
      float hx = Math.abs(x1 - x0) * 0.5F;
      float hz = Math.abs(z1 - z0) * 0.5F;
      this.bar(part, y0, x, z, hx, hz, y1, x, z, hx, hz);
   }

   /** 위(y0)와 아래(y1)의 굵기와 중심이 다른 네모 기둥. */
   public void bar(int part, float y0, float x0, float z0, float hx0, float hz0, float y1, float x1, float z1, float hx1, float hz1) {
      this.use(part);
      Vector3f a = new Vector3f(x0 - hx0, y0, z0 - hz0);
      Vector3f b = new Vector3f(x0 + hx0, y0, z0 - hz0);
      Vector3f c = new Vector3f(x0 + hx0, y0, z0 + hz0);
      Vector3f d = new Vector3f(x0 - hx0, y0, z0 + hz0);
      Vector3f e = new Vector3f(x1 - hx1, y1, z1 - hz1);
      Vector3f f = new Vector3f(x1 + hx1, y1, z1 - hz1);
      Vector3f g = new Vector3f(x1 + hx1, y1, z1 + hz1);
      Vector3f h = new Vector3f(x1 - hx1, y1, z1 + hz1);
      this.face(b, a, e, f);
      this.face(d, c, g, h);
      this.face(c, b, f, g);
      this.face(a, d, h, e);
      this.face(a, b, c, d);
      this.face(h, g, f, e);
   }

   private static final float CELL = 0.5F / 64.0F;
   private static final Vector3f[] SIDES = {new Vector3f(), new Vector3f(), new Vector3f()};

   /** 알갱이 하나. 수백 개씩 그리므로 새 벡터를 만들지 않는다. half 는 한 변의 절반. */
   public void grain(int part, float x, float y, float z, float half) {
      this.use(part);
      Vector3f at = this.frame.transformPosition(x, y, z, this.edge).div(16.0F);
      float cx = at.x;
      float cy = at.y;
      float cz = at.z;
      this.frame.transformDirection(half / 16.0F, 0.0F, 0.0F, SIDES[0]);
      this.frame.transformDirection(0.0F, half / 16.0F, 0.0F, SIDES[1]);
      this.frame.transformDirection(0.0F, 0.0F, half / 16.0F, SIDES[2]);
      float scale = 1.0F / Math.max(1.0E-6F, SIDES[0].length());
      for (int axis = 0; axis < 3; axis++) {
         Vector3f n = SIDES[axis];
         Vector3f u = SIDES[(axis + 1) % 3];
         Vector3f v = SIDES[(axis + 2) % 3];
         for (float s = -1.0F; s <= 1.0F; s += 2.0F) {
            this.corner(cx, cy, cz, n, u, v, s, -s, -1.0F, scale);
            this.corner(cx, cy, cz, n, u, v, s, s, -1.0F, scale);
            this.corner(cx, cy, cz, n, u, v, s, s, 1.0F, scale);
            this.corner(cx, cy, cz, n, u, v, s, -s, 1.0F, scale);
         }
      }
   }

   private void corner(float x, float y, float z, Vector3f n, Vector3f u, Vector3f v, float s, float a, float b, float scale) {
      this.out.addVertex(this.pose, x + n.x * s + u.x * a + v.x * b, y + n.y * s + u.y * a + v.y * b, z + n.z * s + u.z * a + v.z * b)
         .setColor(this.color).setUv(CELL, CELL).setOverlay(this.overlay).setLight(this.bright)
         .setNormal(this.pose, n.x * s * scale, n.y * s * scale, n.z * s * scale);
   }

   /** 칼날이 지나간 자국. 네 점은 이미 옮겨진 좌표이고, 앞쪽(a, b)이 더 밝다. */
   public void trail(int rgb, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float head, float tail) {
      int near = dim(rgb, head);
      int far = dim(rgb, tail);
      this.mark(a, near);
      this.mark(b, near);
      this.mark(c, far);
      this.mark(d, far);
      this.mark(d, far);
      this.mark(c, far);
      this.mark(b, near);
      this.mark(a, near);
   }

   private static int dim(int rgb, float strength) {
      return 0xFF000000 | (int)((rgb >> 16 & 255) * strength) << 16 | (int)((rgb >> 8 & 255) * strength) << 8 | (int)((rgb & 255) * strength);
   }

   private void mark(Vector3f at, int rgb) {
      this.out.addVertex(this.pose, at.x / 16.0F, at.y / 16.0F, at.z / 16.0F).setColor(rgb).setUv(CELL, CELL).setOverlay(this.overlay)
         .setLight(LightTexture.FULL_BRIGHT).setNormal(this.pose, 0.0F, 1.0F, 0.0F);
   }

   /** 스스로 빛나는 홀로그램 점. strength 가 낮으면 어두워진다. */
   public void dot(float x0, float x1, float y0, float y1, float z, float strength) {
      this.use(ImplantPaint.LIGHTS);
      int full = this.color;
      int red = (int)((full >> 16 & 255) * strength);
      int green = (int)((full >> 8 & 255) * strength);
      int blue = (int)((full & 255) * strength);
      this.color = 0xFF000000 | red << 16 | green << 8 | blue;
      this.face(new Vector3f(x0, y0, z), new Vector3f(x1, y0, z), new Vector3f(x1, y1, z), new Vector3f(x0, y1, z));
      this.face(new Vector3f(x1, y0, z), new Vector3f(x0, y0, z), new Vector3f(x0, y1, z), new Vector3f(x1, y1, z));
   }

   /** x 축을 따라 누운 팔각 원판. */
   public void drum(int part, float x, float y, float z, float radius, float half) {
      this.use(part);
      Vector3f[] left = new Vector3f[8];
      Vector3f[] right = new Vector3f[8];
      for (int i = 0; i < 8; i++) {
         float angle = (i + 0.5F) * Mth.HALF_PI / 2.0F;
         left[i] = new Vector3f(x - half, y + Mth.sin(angle) * radius, z + Mth.cos(angle) * radius);
         right[i] = new Vector3f(x + half, left[i].y, left[i].z);
      }
      for (int i = 0; i < 8; i++) {
         this.face(left[i], right[i], right[(i + 1) % 8], left[(i + 1) % 8]);
      }
      int size = cells(radius * 2.0F);
      for (Vector3f[] ring : new Vector3f[][]{left, right}) {
         Vector3f normal = this.frame.transformDirection(new Vector3f(ring == left ? -1.0F : 1.0F, 0.0F, 0.0F));
         for (int i = 0; i < 6; i += 2) {
            for (Vector3f point : new Vector3f[]{ring[0], ring[i + 1], ring[i + 2], ring[Math.min(7, i + 3)]}) {
               float u = Mth.clamp((point.z - z) / radius * 0.5F + 0.5F, 0.01F, 0.99F);
               float v = Mth.clamp((point.y - y) / radius * 0.5F + 0.5F, 0.01F, 0.99F);
               this.vertex(point, (START[size] + u * size) / 64.0F, (START[size] + v * size) / 64.0F, normal);
            }
         }
      }
   }

   /** 몸통 아래를 감싸 다리와 꼬리를 이어 주는 골반 장치. */
   public static void belt(ChromePen pen, ModelPart body) {
      pen.frame.translation(body.x, body.y, body.z).rotateZYX(body.zRot, body.yRot, body.xRot);
      pen.waist();
   }

   public void waist() {
      this.box(ImplantPaint.FRAME, -4.3F, 4.3F, 10.6F, 12.6F, -2.3F, 2.3F);
      this.box(ImplantPaint.SHELLS, -4.9F, -4.2F, 10.0F, 13.0F, -1.5F, 1.5F);
      this.box(ImplantPaint.SHELLS, 4.2F, 4.9F, 10.0F, 13.0F, -1.5F, 1.5F);
      this.box(ImplantPaint.LIGHTS, -0.5F, 0.5F, 11.1F, 12.1F, -2.5F, -2.2F);
   }
}
