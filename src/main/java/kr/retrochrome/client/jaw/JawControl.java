package kr.retrochrome.client.jaw;

import com.mojang.blaze3d.vertex.PoseStack;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.RetroConfig;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.jaw.Jaw;
import kr.retrochrome.shotgun.Shotgun;
import kr.retrochrome.strider.Strides;
import kr.retrochrome.strider.Strides.Mode;
import kr.retrochrome.tail.Tail;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** 내 좌클릭을 턱에 전하고, 1인칭에서 화면 아래로 집게를 보여 준다. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class JawControl {
   private JawControl() {
   }

   @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
   public static void click(InputEvent.InteractionKeyMappingTriggered event) {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (player == null || !event.isAttack() || player.isSpectator() || Shotgun.out(player) || !Retro.HOLO_MANDIBLES.active(player)) {
         return;
      }
      HitResult hit = minecraft.hitResult;
      Mode mode = Strides.mode(player);
      if (hit != null && hit.getType() == HitResult.Type.BLOCK || mode == Mode.LEAP || mode == Mode.POUNCE) {
         return;
      }
      double range = RetroConfig.get(RetroConfig.JAW_RANGE);
      Entity target = hit instanceof EntityHitResult entity ? entity.getEntity() : null;
      if (target == null) {
         Vec3 look = player.getViewVector(1.0F);
         for (Entity near : player.level().getEntities(player, player.getBoundingBox().inflate(range), near -> Strides.prey(player, near) && Strides.hostile(player, near))) {
            Vec3 to = near.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
            if (to.dot(look) > 0.6 && player.hasLineOfSight(near) && (target == null || near.distanceToSqr(player) < target.distanceToSqr(player))) {
               target = near;
            }
         }
      }
      if (target != null && Strides.prey(player, target) && Tail.gap(player, target) <= range) {
         PacketDistributor.sendToServer(new Jaw.Request(target.getId()));
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
   public static void hand(RenderHandEvent event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || event.getHand() != InteractionHand.MAIN_HAND || player.isInvisible() || !JawAnim.wears(player)) {
         return;
      }
      JawAnim anim = JawAnim.of(player);
      float tick = event.getPartialTick();
      float reach = anim.reach(tick);
      if (reach < 0.02F) {
         return;
      }
      float gape = anim.gape(tick);
      PoseStack stack = event.getPoseStack();
      stack.pushPose();
      stack.translate(0.0F, Mth.lerp(reach, -0.75F, -0.4F), -0.32F);
      ChromePen pen = new ChromePen(
         stack.last(), event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), event.getPackedLight(), OverlayTexture.NO_OVERLAY,
         ImplantPaint.colors(player, Retro.HOLO_MANDIBLES)
      );
      for (float side = -1.0F; side <= 1.0F; side += 2.0F) {
         JawAnim.mandible(pen, new Matrix4f(), new Vector3f(side * 6.4F, 0.0F, 0.0F), side, reach, gape, 1.1F + anim.size() * 0.15F, 0.8F, 0.98F);
      }
      ItemStack food = anim.food(tick);
      if (!food.isEmpty()) {
         stack.translate(0.0F, Mth.lerp(anim.lift(tick), -5.0F, 0.6F) / 16.0F, -9.0F / 16.0F);
         stack.scale(0.4F, 0.4F, 0.4F);
         Minecraft.getInstance().getItemRenderer().renderStatic(
            food, ItemDisplayContext.FIXED, event.getPackedLight(), OverlayTexture.NO_OVERLAY, stack, event.getMultiBufferSource(), player.level(), player.getId()
         );
      }
      stack.popPose();
   }
}
