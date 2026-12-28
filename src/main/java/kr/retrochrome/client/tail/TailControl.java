package kr.retrochrome.client.tail;

import com.mojang.blaze3d.vertex.PoseStack;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.RetroConfig;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.shotgun.Shotgun;
import kr.retrochrome.strider.Strides;
import kr.retrochrome.strider.Strides.Mode;
import kr.retrochrome.tail.Tail;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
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
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 내 좌클릭을 꼬리에 전하고, 1인칭에서 어깨 너머로 찌르는 꼬리를 그린다. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class TailControl {
   private TailControl() {
   }

   /** 총 모드가 공격을 가로채도 꼬리는 움직이도록 취소된 입력도 받는다. */
   @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
   public static void click(InputEvent.InteractionKeyMappingTriggered event) {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (player == null || !event.isAttack() || player.isSpectator() || Shotgun.out(player) || !Retro.SCORPION_TAIL.active(player)) {
         return;
      }
      HitResult hit = minecraft.hitResult;
      Mode mode = Strides.mode(player);
      if (hit != null && hit.getType() == HitResult.Type.BLOCK || mode == Mode.LEAP || mode == Mode.POUNCE) {
         return;
      }
      Entity target = hit instanceof EntityHitResult entity ? entity.getEntity() : null;
      if (target == null) {
         target = choose(player);
      }
      if (target != null && Strides.prey(player, target) && Tail.gap(player, target) <= RetroConfig.get(RetroConfig.TAIL_RANGE)) {
         PacketDistributor.sendToServer(new Tail.Request(target.getId()));
      }
   }

   private static Entity choose(LocalPlayer player) {
      double range = RetroConfig.get(RetroConfig.TAIL_RANGE);
      Vec3 eye = player.getEyePosition();
      Vec3 look = player.getViewVector(1.0F);
      Entity best = null;
      double least = Double.MAX_VALUE;
      for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(range), entity -> Strides.prey(player, entity))) {
         Vec3 to = entity.getBoundingBox().getCenter().subtract(eye);
         double cosine = to.dot(look) / Math.max(1.0E-4, to.length());
         double score = Tail.gap(player, entity) * 0.3 + (1.0 - cosine) * 4.0;
         if (cosine > (Strides.hostile(player, entity) ? 0.55 : 0.97) && Tail.gap(player, entity) <= range && score < least
            && player.level().clip(new ClipContext(eye, eye.add(to), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) {
            least = score;
            best = entity;
         }
      }
      return best;
   }

   @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
   public static void hand(RenderHandEvent event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || event.getHand() != InteractionHand.MAIN_HAND || player.isInvisible() || !TailAnim.wears(player)) {
         return;
      }
      TailAnim anim = TailAnim.of(player);
      float tick = event.getPartialTick();
      float reach = anim == null ? 0.0F : anim.reach(tick);
      Vec3 at = anim == null ? null : anim.target(tick);
      if (reach <= 0.01F || at == null) {
         return;
      }
      Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
      Vector3f goal = at.subtract(camera.getPosition()).toVector3f();
      new Quaternionf(camera.rotation()).conjugate().transform(goal).mul(16.0F);
      goal.z = Math.min(goal.z, -14.0F);
      Vector3f[] rest = new Vector3f[TailAnim.JOINTS];
      for (int i = 0; i < rest.length; i++) {
         rest[i] = new Vector3f(18.0F, 26.0F - i, 10.0F - i * 2.0F);
      }
      Vector3f[] line = TailAnim.reach(rest, new Vector3f(17.0F, 20.0F, -6.0F), new Vector3f(10.0F, 13.0F, -18.0F), goal, new Vector3f(0.0F, -1.0F, 0.0F), reach);
      PoseStack stack = event.getPoseStack();
      stack.pushPose();
      ChromePen pen = new ChromePen(
         stack.last(), event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), event.getPackedLight(), OverlayTexture.NO_OVERLAY,
         ImplantPaint.colors(player, Retro.SCORPION_TAIL)
      );
      TailLayer.draw(pen, line, new Vector3f(0.0F, 1.0F, 0.0F));
      stack.popPose();
   }
}
