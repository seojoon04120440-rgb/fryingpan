package kr.retrochrome.client.nano;

import java.util.Random;
import java.util.function.Function;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.client.nano.NanoAnim.Shape;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 칼날. 알갱이가 팔뚝에서 흘러나와 쌓이고, 뿌리부터 단단한 금속으로 굳는다. 팔 좌표는 +y 가 손끝, x 가 칼날의 두께. */
final class NanoBlade {
   private static final int COUNT = 620;
   /** 스킨 픽셀 하나의 절반. */
   static final float GRAIN = 0.25F;
   private static final float ROOT = 11.0F;
   /** 칼날의 {길이 비율, 폭 비율}. 끝으로 갈수록 계단처럼 좁아진다. */
   private static final float[][] STEPS = {{0.0F, 0.8F}, {0.08F, 1.0F}, {0.6F, 0.84F}, {0.72F, 0.66F}, {0.82F, 0.46F}, {0.9F, 0.28F}, {0.96F, 0.12F}, {1.0F, 0.0F}};
   private static final float[] X = new float[COUNT];
   private static final float[] Y = new float[COUNT];
   private static final float[] Z = new float[COUNT];
   private static final float[] R = new float[COUNT];
   private static final float[] A = new float[COUNT];

   static {
      Random random = new Random(7L);
      for (int i = 0; i < COUNT; i++) {
         Y[i] = (i + random.nextFloat()) / COUNT;
         X[i] = random.nextFloat() * 2.0F - 1.0F;
         Z[i] = (random.nextFloat() * 2.0F - 1.0F) * taper(Y[i]);
         R[i] = random.nextFloat();
         A[i] = random.nextFloat() * Mth.TWO_PI;
      }
   }

   private NanoBlade() {
   }

   private static float taper(float y) {
      for (int i = STEPS.length - 2; i >= 0; i--) {
         if (y >= STEPS[i][0]) {
            return STEPS[i][1];
         }
      }
      return 1.0F;
   }

   /**
    * @param other 알갱이를 빌려주는 팔이면, 받는 쪽 칼날의 좌표와 모양
    */
   static void draw(ChromePen pen, Matrix4f arm, float fold, Shape shape, Matrix4f other, Shape great, float age) {
      if (shape.form() <= 0.0F) {
         return;
      }
      Matrix4f base = new Matrix4f(arm);
      sleeve(pen, base, Mth.clamp(shape.form() * 2.2F, 0.0F, 1.0F), shape.wide());
      if (fold > 0.0F) {
         base.translate(0.0F, 9.6F, 1.2F * fold).rotateX(fold * 2.75F).translate(0.0F, -9.6F, 0.0F);
      }
      if (shape.solid() > 0.0F) {
         metal(pen, base, shape);
      }
      float form = shape.form();
      if (shape.solid() < 1.0F) {
         swarm(pen, arm, base, shape, form, other, great, age);
      }
   }

   /** 손과 손목을 덮는 검은 칼자루. 팔이 그대로 칼날로 이어진다. */
   private static void sleeve(ChromePen pen, Matrix4f base, float cover, boolean wide) {
      float grown = NanoAnim.ease(cover);
      if (grown <= 0.0F) {
         return;
      }
      pen.frame.set(base);
      float end = Mth.lerp(grown, 6.2F, 10.4F);
      if (wide) {
         // 접힌 팔 장비까지 통째로 덮는다.
         pen.box(ImplantPaint.FRAME, -2.75F, 2.75F, 2.4F, Mth.lerp(grown, 2.8F, 9.6F), -2.95F, 2.6F);
      }
      pen.box(ImplantPaint.FRAME, -2.1F, 2.1F, 6.6F, end, -2.1F, 2.1F);
      if (grown > 0.95F) {
         pen.box(ImplantPaint.SHELLS, -2.25F, 2.25F, 6.4F, 6.9F, -2.25F, 2.25F);
         pen.box(ImplantPaint.SHELLS, -1.5F, 1.5F, 10.3F, 11.2F, -1.9F, 1.9F);
      }
   }

   private static void metal(ChromePen pen, Matrix4f base, Shape shape) {
      float length = shape.length();
      float w = shape.width();
      float t = shape.thick();
      float top = length * shape.solid();
      pen.frame.set(base).translate(0.0F, ROOT, 0.0F);
      for (int i = 0; i < STEPS.length - 1; i++) {
         float from = STEPS[i][0] * length;
         float to = Math.min(STEPS[i + 1][0] * length, top);
         if (to <= from) {
            break;
         }
         float half = w * STEPS[i][1];
         pen.box(ImplantPaint.BLADES, -t, t, from, to, -half, half);
         // 양쪽 날
         float edge = (0.34F + w * 0.12F) * (0.45F + 0.55F * STEPS[i][1]);
         pen.box(ImplantPaint.PLATES, -t * 0.45F, t * 0.45F, from, to, half, half + edge);
         pen.box(ImplantPaint.PLATES, -t * 0.45F, t * 0.45F, from, to, -half - edge, -half);
      }
      float seam = Math.min(length * 0.7F, top);
      if (seam > 0.6F) {
         pen.box(ImplantPaint.LIGHTS, -t - 0.05F, t + 0.05F, 0.5F, seam, -w * 0.07F - 0.06F, w * 0.07F + 0.06F);
      }
      // 다 굳는 순간 뿌리에서 끝으로 빛이 한 번 지나간다.
      if (shape.sheen() > 0.0F && shape.sheen() < 1.0F) {
         float at = shape.sheen() * length;
         float half = w * taper(shape.sheen()) + 0.45F;
         pen.box(ImplantPaint.LIGHTS, -t - 0.08F, t + 0.08F, at - 0.9F, Math.min(length, at + 0.9F), -half, half);
      }
   }

   private static void swarm(ChromePen pen, Matrix4f arm, Matrix4f base, Shape shape, float form, Matrix4f other, Shape great, float age) {
      Vector3f start = new Vector3f();
      Vector3f middle = new Vector3f();
      Vector3f goal = new Vector3f();
      pen.frame.identity();
      float front = form * 1.45F;
      boolean lend = shape.lend() > 0.0F && other != null && great != null;
      for (int i = 0; i < COUNT; i++) {
         float y = Y[i];
         if (y < shape.solid() - 0.02F) {
            continue;
         }
         // 이미 다 나온 칼날이 풀릴 때는 제자리에서 들썩인다.
         float go = form >= 1.0F ? 1.0F : NanoAnim.ease((front - y * 0.85F - R[i] * 0.12F) / 0.42F);
         if (go <= 0.0F) {
            continue;
         }
         float loose = form >= 1.0F && !lend ? 0.45F : 0.12F;
         float wave = Mth.sin(age * 0.9F + A[i]) * loose;
         base.transformPosition(X[i] * shape.thick() + wave * 0.5F, ROOT + y * shape.length(), Z[i] * shape.width() + Mth.cos(age * 0.8F + A[i] * 2.0F) * loose, goal);
         if (lend) {
            float k = NanoAnim.ease(shape.lend() * 1.7F - R[i] * 0.7F);
            if (k >= 1.0F) {
               continue;
            }
            other.transformPosition(X[i] * great.thick(), ROOT + y * great.length() * 0.9F, Z[i] * great.width(), middle);
            goal.lerp(middle, k);
            goal.y -= Mth.sin(k * Mth.PI) * (1.5F + R[i] * 2.5F);
         }
         if (go < 1.0F) {
            // 팔뚝 겉을 타고 흘러 손목을 돌아 나온다.
            float turn = A[i] + go * 3.0F;
            arm.transformPosition(Mth.sin(turn) * 2.35F, Mth.lerp(go, 1.0F + R[i] * 6.0F, 10.5F), Mth.cos(turn) * 2.35F, start);
            goal.set(Mth.lerp(go * go, start.x, goal.x), Mth.lerp(go * go, start.y, goal.y), Mth.lerp(go * go, start.z, goal.z));
         }
         int part = R[i] < 0.62F ? ImplantPaint.BLADES : R[i] < 0.9F ? ImplantPaint.FRAME : R[i] < 0.97F ? ImplantPaint.PLATES : ImplantPaint.LIGHTS;
         pen.grain(part, goal.x, goal.y, goal.z, GRAIN * (0.8F + 0.5F * R[i]));
      }
   }

   /** 칼날이 지나간 궤적. frames 는 그 시각의 팔 좌표를 돌려준다. */
   static void trail(ChromePen glow, Function<Float, Matrix4f> frames, float time, float from, float until, Shape shape, int rgb, float power) {
      float fade = 1.0F - NanoAnim.ease((time - until) / 2.5F);
      if (time < from || fade <= 0.0F) {
         return;
      }
      float head = Math.min(time, until);
      int steps = 9;
      Vector3f a = new Vector3f();
      Vector3f b = new Vector3f();
      Vector3f c = new Vector3f();
      Vector3f d = new Vector3f();
      float inner = ROOT + shape.length() * 0.35F;
      float outer = ROOT + shape.length();
      for (int i = 0; i < steps; i++) {
         float near = head - i * 0.24F;
         float far = near - 0.24F;
         if (far < from) {
            break;
         }
         Matrix4f now = frames.apply(near);
         Matrix4f old = frames.apply(far);
         now.transformPosition(0.0F, inner, 0.0F, a);
         now.transformPosition(0.0F, outer, 0.0F, b);
         old.transformPosition(0.0F, outer, 0.0F, c);
         old.transformPosition(0.0F, inner, 0.0F, d);
         glow.trail(rgb, a, b, c, d, fade * power * (1.0F - i / (float)steps), fade * power * (1.0F - (i + 1) / (float)steps));
      }
   }
}
