package kr.retrochrome.client.tail;

import com.mojang.blaze3d.vertex.PoseStack;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.Retro;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.client.strider.StrideAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 허리에서 나온 황동 마디와 독침. */
public final class TailLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
   public TailLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
      super(parent);
   }

   @Override
   public void render(
      PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float amount, float tick, float age, float yaw, float pitch
   ) {
      TailAnim anim = TailAnim.of(player);
      if (anim == null || player.isInvisible() || player.isSpectator() || !TailAnim.wears(player)) {
         return;
      }
      ModelPart body = this.getParentModel().body;
      Vector3f goal = null;
      Vec3 target = anim.reach(tick) > 0.0F ? anim.target(tick) : null;
      if (target != null) {
         Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
         goal = new Matrix4f(stack.last().pose()).invert().transformPosition(target.subtract(camera).toVector3f()).mul(16.0F);
      }
      ChromePen pen = new ChromePen(
         stack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), light, LivingEntityRenderer.getOverlayCoords(player, 0.0F),
         ImplantPaint.colors(player, Retro.SCORPION_TAIL)
      );
      if (!StrideAnim.wears(player)) {
         ChromePen.belt(pen, body);
      }
      Vector3f outward = new Matrix4f().rotateZYX(body.zRot, body.yRot, body.xRot).transformDirection(new Vector3f(0.0F, 1.0F, 0.0F));
      draw(pen, anim.line(player, body, tick, goal), outward);
   }

   /** 꾸미기 화면에 보여 줄 말린 꼬리. */
   public static void preview(ChromePen pen) {
      draw(pen, TailAnim.still(new Vector3f(0.0F, 9.0F, -7.0F)), new Vector3f(0.0F, 1.0F, 0.0F));
   }

   /** outward = 첫 마디에서 말린 바깥쪽. */
   static void draw(ChromePen pen, Vector3f[] line, Vector3f outward) {
      Vector3f out = new Vector3f(outward);
      Vector3f before = null;
      for (int i = 0; i <= TailAnim.SEGMENTS; i++) {
         Vector3f way = new Vector3f(line[i + 1]).sub(line[i]);
         if (way.lengthSquared() < 1.0E-4F) {
            continue;
         }
         way.normalize();
         if (before != null) {
            new Quaternionf().rotationTo(before, way).transform(out);
         }
         before = way;
         float length = pen.along(line[i], line[i + 1], out);
         if (i == TailAnim.SEGMENTS) {
            sting(pen);
            return;
         }
         float w = Mth.lerp(i / (TailAnim.SEGMENTS - 1.0F), 1.75F, 1.1F);
         float shell = length <= 4.6F ? length : 4.6F + (length - 4.6F) * 0.45F;
         // 이음매, 뻗었을 때 드러나는 속심, 황동 껍데기, 바깥쪽 강철 등판
         pen.drum(ImplantPaint.FRAME, 0.0F, 0.0F, 0.0F, w * 0.82F, w * 0.95F);
         pen.bar(ImplantPaint.FRAME, 0.0F, 0.0F, 0.0F, w * 0.45F, w * 0.45F, length, 0.0F, 0.0F, w * 0.45F, w * 0.45F);
         pen.bar(ImplantPaint.SHELLS, 0.7F, 0.0F, 0.0F, w * 0.78F, w * 0.78F, shell * 0.55F, 0.0F, 0.0F, w, w * 0.95F);
         pen.bar(ImplantPaint.SHELLS, shell * 0.55F, 0.0F, 0.0F, w, w * 0.95F, shell - 0.5F, 0.0F, 0.0F, w * 0.72F, w * 0.72F);
         pen.bar(ImplantPaint.PLATES, 0.9F, 0.0F, w * 0.85F, w * 0.55F, 0.3F, shell - 0.2F, 0.0F, w * 1.1F, w * 0.4F, 0.35F);
      }
   }

   private static void sting(ChromePen pen) {
      pen.drum(ImplantPaint.FRAME, 0.0F, 0.0F, 0.0F, 1.0F, 1.15F);
      pen.bar(ImplantPaint.LIGHTS, 0.5F, 0.0F, 0.1F, 0.8F, 0.8F, 1.7F, 0.0F, 0.2F, 1.3F, 1.3F);
      pen.bar(ImplantPaint.LIGHTS, 1.7F, 0.0F, 0.2F, 1.3F, 1.3F, 3.2F, 0.0F, 0.1F, 0.7F, 0.7F);
      for (int side = -1; side <= 1; side += 2) {
         pen.bar(ImplantPaint.SHELLS, 0.4F, side * 0.95F, 0.1F, 0.22F, 0.45F, 1.7F, side * 1.4F, 0.2F, 0.22F, 0.5F);
         pen.bar(ImplantPaint.SHELLS, 1.7F, side * 1.4F, 0.2F, 0.22F, 0.5F, 3.4F, side * 0.6F, 0.1F, 0.22F, 0.5F);
      }
      pen.bar(ImplantPaint.PLATES, 3.0F, 0.0F, 0.1F, 0.75F, 0.8F, 4.0F, 0.0F, 0.1F, 0.55F, 0.65F);
      pen.bar(ImplantPaint.BLADES, 3.9F, 0.0F, 0.1F, 0.4F, 0.6F, 5.8F, 0.0F, -0.15F, 0.25F, 0.4F);
      pen.bar(ImplantPaint.BLADES, 5.8F, 0.0F, -0.15F, 0.25F, 0.4F, 7.5F, 0.0F, -0.9F, 0.05F, 0.05F);
   }
}
