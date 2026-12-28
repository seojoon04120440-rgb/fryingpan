package kr.retrochrome.client.jaw;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import kr.retrochrome.Retro;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.jaw.Jaw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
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
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

/** 얼굴 아래판, 집게, 입가의 홀로그램. */
public final class JawLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
   private static ModelPart face;

   public JawLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
      super(parent);
   }

   @Override
   public void render(
      PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float amount, float tick, float age, float yaw, float pitch
   ) {
      if (player.isInvisible() || player.isSpectator() || !JawAnim.wears(player)) {
         return;
      }
      JawAnim anim = JawAnim.of(player);
      ModelPart head = this.getParentModel().head;
      Matrix4f frame = new Matrix4f().translation(head.x, head.y, head.z).rotateZYX(head.zRot, head.yRot, head.xRot);
      ChromePen pen = new ChromePen(
         stack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), light, LivingEntityRenderer.getOverlayCoords(player, 0.0F),
         ImplantPaint.colors(player, Retro.HOLO_MANDIBLES)
      );
      JawAnim.draw(pen, frame, anim.reach(tick), anim.gape(tick), anim.size());
      JawAnim.glow(light(stack, buffers, pen), frame, anim.reach(tick), player.getData(Jaw.HOLOGRAM), Jaw.look(player).mood(), player.tickCount + tick);
      ItemStack food = anim.food(tick);
      if (!food.isEmpty()) {
         stack.pushPose();
         head.translateAndRotate(stack);
         stack.translate(0.0F, Mth.lerp(anim.lift(tick), 5.0F, -0.8F) / 16.0F, -7.6F / 16.0F);
         stack.mulPose(Axis.ZP.rotationDegrees(180.0F));
         stack.scale(0.42F, 0.42F, 0.42F);
         Minecraft.getInstance().getItemRenderer().renderStatic(food, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, stack, buffers, player.level(), player.getId());
         stack.popPose();
      }
   }

   /** 그림자를 받지 않고 빛만 더하는 붓. */
   private static ChromePen light(PoseStack stack, MultiBufferSource buffers, ChromePen pen) {
      return pen.with(stack.last(), buffers.getBuffer(RenderType.eyes(ChromePen.TEXTURE)));
   }

   /** 꾸미기 화면: 내 얼굴에 달린 턱. 그리고 있는 상태의 그림을 보여 준다. */
   public static void preview(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer player, int[] colors) {
      if (face == null) {
         face = Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER).getChild("head");
      }
      face.setPos(0.0F, 0.0F, 0.0F);
      pose.translate(0.0F, 0.25F, 0.0F);
      if (player != null) {
         face.render(pose, buffers.getBuffer(RenderType.entityTranslucent(player.getSkin().texture())), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
      }
      ChromePen pen = new ChromePen(
         pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, colors
      );
      float time = (System.currentTimeMillis() % 3600000L) / 50.0F;
      // 가끔 집게를 폈다 접어 보여 준다.
      float show = Mth.clamp(Mth.sin(time * 0.05F) * 4.0F - 2.6F, 0.0F, 1.0F);
      JawAnim.draw(pen, new Matrix4f(), show, show * (0.5F + 0.5F * Mth.sin(time * 0.35F)), 1.0F);
      JawAnim.glow(light(pose, buffers, pen), new Matrix4f(), show, HologramEditor.shown(player), HologramEditor.mood(), time);
   }
}
