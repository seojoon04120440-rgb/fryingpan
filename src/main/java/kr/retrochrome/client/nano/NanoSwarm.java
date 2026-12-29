package kr.retrochrome.client.nano;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.client.strider.StrideAnim;
import kr.retrochrome.nano.Nano;
import kr.retrochrome.nano.Nano.State;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/** 대시하는 동안 몸 대신 그리는 알갱이 떼. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class NanoSwarm {
   static final float LENGTH = 8.5F;
   /** 몸 겉면의 점: x, 높이, z, 흩어질 방향 셋, 난수. */
   private static final float[][] POINTS;

   static {
      Random random = new Random(11L);
      List<float[]> points = new ArrayList<>();
      shell(points, random, 0.0F, 28.0F, 4.0F, 4.0F, 4.0F, 460);
      shell(points, random, 0.0F, 18.0F, 4.0F, 6.0F, 2.0F, 440);
      for (float s = -1.0F; s <= 1.0F; s += 2.0F) {
         shell(points, random, s * 6.0F, 18.0F, 2.0F, 6.0F, 2.0F, 260);
         shell(points, random, s * 2.0F, 6.0F, 2.0F, 6.0F, 2.0F, 260);
      }
      POINTS = points.toArray(new float[0][]);
   }

   private NanoSwarm() {
   }

   private static void shell(List<float[]> points, Random random, float x, float y, float hx, float hy, float hz, int count) {
      for (int i = 0; i < count; i++) {
         float a = random.nextFloat() * 2.0F - 1.0F;
         float b = random.nextFloat() * 2.0F - 1.0F;
         float c = random.nextFloat() * 2.0F - 1.0F;
         float side = random.nextBoolean() ? 1.0F : -1.0F;
         float pick = random.nextFloat() * (hy * hz + hx * hz + hx * hy);
         if (pick < hy * hz) {
            a = side;
         } else if (pick < hy * hz + hx * hz) {
            b = side;
         } else {
            c = side;
         }
         points.add(new float[]{
            x + a * hx, y + b * hy, c * hz, random.nextFloat() * 2.0F - 1.0F, random.nextFloat() * 2.0F - 1.0F, random.nextFloat() * 2.0F - 1.0F, random.nextFloat()
         });
      }
   }

   private static float loose(float time) {
      return NanoAnim.ease(time / 1.6F) * (1.0F - NanoAnim.ease((time - 4.2F) / 3.6F));
   }

   public static boolean scattered(AbstractClientPlayer player, float tick) {
      return NanoAnim.known(player) && NanoAnim.of(player).dash(tick) < LENGTH;
   }

   @SubscribeEvent
   public static void body(RenderPlayerEvent.Pre event) {
      if (!(event.getEntity() instanceof AbstractClientPlayer player) || player.isInvisible() || player.isSpectator()) {
         return;
      }
      float tick = event.getPartialTick();
      if (!scattered(player, tick)) {
         return;
      }
      event.setCanceled(true);
      NanoAnim anim = NanoAnim.of(player);
      float time = anim.dash(tick);
      float loose = loose(time);
      float yaw = -Mth.rotLerp(tick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
      float sin = Mth.sin(yaw);
      float cos = Mth.cos(yaw);
      float squash = 1.0F - 0.42F * Math.max(StrideAnim.weight(player, tick), player.isCrouching() ? 0.3F : 0.0F);
      PoseStack stack = event.getPoseStack();
      ChromePen pen = new ChromePen(
         stack.last(), event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), event.getPackedLight(),
         OverlayTexture.NO_OVERLAY, ImplantPaint.colors(player, Retro.NANO_CORE)
      );
      Vec3 here = player.getPosition(tick);
      for (float[] point : POINTS) {
         Vec3 at = anim.past(player, tick, point[6] * 3.2F * loose);
         float spread = loose * (3.0F + 6.0F * point[6]);
         float swirl = time * 0.7F + point[6] * 6.0F;
         float x = point[0] * cos + point[2] * sin + (point[3] + Mth.sin(swirl) * 0.4F) * spread;
         float z = -point[0] * sin + point[2] * cos + (point[5] + Mth.cos(swirl) * 0.4F) * spread;
         float y = point[1] * 0.94F * squash + point[4] * spread * 0.8F;
         pen.grain(
            color(point[6]), (float)(at.x - here.x) * 16.0F + x, (float)(at.y - here.y) * 16.0F + Math.max(0.3F, y), (float)(at.z - here.z) * 16.0F + z,
            NanoBlade.GRAIN * (1.15F + (1.0F - loose) * 0.9F)
         );
      }
   }

   private static int color(float random) {
      float roll = Mth.frac(random * 7.31F);
      return roll < 0.55F ? ImplantPaint.BLADES : roll < 0.85F ? ImplantPaint.FRAME : roll < 0.95F ? ImplantPaint.PLATES : ImplantPaint.LIGHTS;
   }

   /** 1인칭: 흩어진 내 몸이 화면 옆으로 스쳐 간다. */
   @SubscribeEvent
   public static void around(RenderLevelStageEvent event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || player == null || !Minecraft.getInstance().options.getCameraType().isFirstPerson()
         || Minecraft.getInstance().getCameraEntity() != player) {
         return;
      }
      float tick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
      if (!scattered(player, tick)) {
         return;
      }
      float time = NanoAnim.of(player).dash(tick);
      float loose = loose(time);
      State state = Nano.state(player);
      Vec3 go = new Vec3(state.dashX(), 0.0, state.dashZ());
      if (go.lengthSqr() < 0.01) {
         return;
      }
      Vec3 aside = new Vec3(-go.z, 0.0, go.x);
      Camera camera = event.getCamera();
      PoseStack stack = event.getPoseStack();
      MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
      stack.pushPose();
      RenderType type = RenderType.entityCutoutNoCull(ChromePen.TEXTURE);
      ChromePen pen = new ChromePen(
         stack.last(), buffers.getBuffer(type), Minecraft.getInstance().getEntityRenderDispatcher().getPackedLightCoords(player, tick), OverlayTexture.NO_OVERLAY,
         ImplantPaint.colors(player, Retro.NANO_CORE)
      );
      for (int i = 0; i < 520; i++) {
         float[] point = POINTS[i * 3 % POINTS.length];
         float turn = point[3] * Mth.PI;
         float ring = 0.55F + 1.1F * Math.abs(point[4]);
         float ahead = 3.6F - Mth.positiveModulo(time * 0.75F + point[6] * 5.0F, 5.0F);
         double side = Mth.cos(turn) * ring;
         double up = Mth.sin(turn) * ring * 0.8F - 0.1F;
         pen.grain(
            color(point[6]), (float)(go.x * ahead + aside.x * side) * 16.0F, (float)up * 16.0F, (float)(go.z * ahead + aside.z * side) * 16.0F,
            NanoBlade.GRAIN * loose * 1.2F
         );
      }
      buffers.endBatch(type);
      stack.popPose();
   }
}
