package kr.retrochrome.mixin.client;

import com.chromeware.cyberware.ImplantColors;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import kr.retrochrome.PaintParts;
import kr.retrochrome.Retro;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.client.jaw.JawLayer;
import kr.retrochrome.client.nano.NanoLayer;
import kr.retrochrome.client.shotgun.ShotgunLayer;
import kr.retrochrome.client.strider.StriderLegs;
import kr.retrochrome.client.tail.TailLayer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.chromeware.client.cyberware.ImplantPreview", remap = false)
public abstract class PaintPreviewMixin {
   @Inject(method = "defaultYaw", at = @At("HEAD"), cancellable = true)
   private static void retrochrome$yaw(String implant, CallbackInfoReturnable<Float> cir) {
      if (implant.equals(PaintParts.TAIL)) {
         cir.setReturnValue(75.0F);
      } else if (implant.equals(PaintParts.SHOTGUN) || implant.equals(PaintParts.NANO)) {
         cir.setReturnValue(60.0F);
      } else if (implant.equals(PaintParts.JAW)) {
         cir.setReturnValue(25.0F);
      }
   }

   @Inject(method = "render", at = @At("HEAD"), cancellable = true)
   private static void retrochrome$render(
      GuiGraphics graphics, AbstractClientPlayer player, String implant, ImplantColors colors,
      float cx, float cy, float size, float yaw, float pitch, float seconds, CallbackInfo ci
   ) {
      if (PaintParts.of(implant) == null) {
         return;
      }
      ci.cancel();
      boolean tail = implant.equals(PaintParts.TAIL);
      PoseStack pose = graphics.pose();
      pose.pushPose();
      pose.translate(cx, cy, 150.0F);
      pose.scale(size, size, -size);
      pose.mulPose(Axis.XP.rotationDegrees(-pitch));
      pose.mulPose(Axis.YP.rotationDegrees(yaw));
      boolean jaw = implant.equals(PaintParts.JAW);
      boolean gun = implant.equals(PaintParts.SHOTGUN);
      boolean nano = implant.equals(PaintParts.NANO);
      float fit = tail ? 0.46F : jaw ? 0.82F : gun ? 0.9F : nano ? 0.52F : 0.72F;
      pose.scale(fit, fit, fit);
      Lighting.setupForEntityInInventory();
      int[] paint = ImplantPaint.colors(colors, tail ? Retro.SCORPION_TAIL : jaw ? Retro.HOLO_MANDIBLES : gun ? Retro.ARM_SHOTGUN : nano ? Retro.NANO_CORE : Retro.MANTID_STRIDERS);
      if (nano) {
         NanoLayer.preview(pose, graphics.bufferSource(), paint);
      } else if (gun) {
         ShotgunLayer.preview(pose, graphics.bufferSource(), paint);
      } else if (jaw) {
         JawLayer.preview(pose, graphics.bufferSource(), player, paint);
      } else {
         ChromePen pen = new ChromePen(
            pose.last(), graphics.bufferSource().getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, paint
         );
         if (tail) {
            TailLayer.preview(pen);
         } else {
            StriderLegs.preview(pen);
         }
      }
      graphics.flush();
      Lighting.setupFor3DItems();
      pose.popPose();
   }
}
