package kr.retrochrome.client.shotgun;

import com.mojang.blaze3d.vertex.PoseStack;
import kr.retrochrome.Retro;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.shotgun.Shotgun;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;

/** 팔뚝 위의 샷건. */
public final class ShotgunLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
   public ShotgunLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
      super(parent);
   }

   @Override
   public void render(
      PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float amount, float tick, float age, float yaw, float pitch
   ) {
      if (player.isInvisible() || player.isSpectator() || !Shotgun.installed(player)) {
         return;
      }
      for (HumanoidArm side : HumanoidArm.values()) {
         ModelPart arm = side == HumanoidArm.LEFT ? this.getParentModel().leftArm : this.getParentModel().rightArm;
         if (!ShotgunAnim.wears(player, side) || !arm.visible) {
            continue;
         }
         Matrix4f frame = new Matrix4f().translation(arm.x, arm.y, arm.z).rotateZYX(arm.zRot, arm.yRot, arm.xRot);
         render(stack, buffers, light, LivingEntityRenderer.getOverlayCoords(player, 0.0F), player, side, frame, tick);
      }
   }

   static void render(PoseStack stack, MultiBufferSource buffers, int light, int overlay, AbstractClientPlayer player, HumanoidArm side, Matrix4f frame, float tick) {
      float s = side == HumanoidArm.LEFT ? 1.0F : -1.0F;
      ShotgunAnim anim = ShotgunAnim.of(player, side);
      ChromePen pen = new ChromePen(
         stack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), light, overlay, ImplantPaint.colors(player, Retro.ARM_SHOTGUN)
      );
      anim.draw(pen, frame, s, tick);
      if (anim.flash(tick) > 0.0F) {
         anim.flash(new ChromePen(stack.last(), buffers.getBuffer(RenderType.eyes(ChromePen.TEXTURE)), light, overlay, ShotgunAnim.fire()), frame, s, tick);
      }
   }

   /** 꾸미기 화면: 팔뚝에 달린 샷건이 가끔 급탄하는 모습을 보여 준다. */
   public static void preview(PoseStack pose, MultiBufferSource buffers, int[] colors) {
      ChromePen pen = new ChromePen(
         pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, colors
      );
      float time = (System.currentTimeMillis() % 6000L) / 6000.0F;
      float out = ShotgunAnim.ease(time / 0.08F) * (1.0F - ShotgunAnim.ease((time - 0.92F) / 0.08F));
      float load = time > 0.35F && time < 0.8F ? (time - 0.35F) / 0.45F : -1.0F;
      Matrix4f frame = new Matrix4f().translation(0.0F, 1.0F, 6.5F).rotateX(-Mth.HALF_PI);
      pen.frame.set(frame).translate(1.0F, 0.0F, 0.0F);
      pen.box(ImplantPaint.SHELLS, -2.0F, 2.0F, 7.6F, 10.0F, -2.0F, 2.0F);
      pen.box(ImplantPaint.FRAME, -1.9F, 1.9F, -1.0F, 7.6F, -1.9F, 1.9F);
      ShotgunAnim.draw(pen, frame, 1.0F, out, 0.0F, load, load < 0.0F || load > 0.75F ? 2 : 0);
   }
}
