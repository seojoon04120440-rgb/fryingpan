package kr.retrochrome.client.nano;

import com.chromeware.client.netrunning.Scanner;
import com.mojang.blaze3d.vertex.PoseStack;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.RetroConfig;
import kr.retrochrome.client.ChromePen;
import kr.retrochrome.client.ImplantPaint;
import kr.retrochrome.client.nano.NanoAnim.Shape;
import kr.retrochrome.client.strider.StrideAnim;
import kr.retrochrome.client.strider.StrideControl;
import kr.retrochrome.nano.Nano;
import kr.retrochrome.strider.Strides.Mode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 좌클릭은 오른팔 칼날, 우클릭은 왼팔 칼날. 꾹 누르면 대검이 자란다. 1인칭 모습과 대시 움직임도 맡는다. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class NanoControl {
   private static final int HOLD = 5;
   private static final float SCALE = 0.72F;
   private static final int[] held = new int[2];
   private static final int[] ready = new int[2];
   private static HumanoidArm growing;
   private static int grown;
   private static int dashing;
   private static double dashX;
   private static double dashZ;

   private NanoControl() {
   }

   public static void reset() {
      held[0] = held[1] = ready[0] = ready[1] = 0;
      growing = null;
      dashing = 0;
   }

   /** 이 클릭이 칼날의 것인가. 도약 중에 덮칠 상대가 있으면 덮치기에 양보한다. */
   public static boolean owns(LocalPlayer player, InputEvent.InteractionKeyMappingTriggered event) {
      if (!event.isAttack() && !event.isUseItem() || !Nano.out(player, event.isAttack() ? HumanoidArm.RIGHT : HumanoidArm.LEFT)) {
         return false;
      }
      Mode mode = StrideControl.state().mode();
      return mode != Mode.POUNCE && !(event.isAttack() && (mode == Mode.LEAP || mode == Mode.WALL) && StrideControl.choose(player) != null);
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public static void click(InputEvent.InteractionKeyMappingTriggered event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || player.isSpectator() || Scanner.active() || !owns(player, event)) {
         return;
      }
      event.setCanceled(true);
      event.setSwingHand(false);
      int side = event.isAttack() ? Nano.RIGHT : Nano.LEFT;
      if (held[side] == 0) {
         held[side] = 1;
         slash(player, side);
      }
   }

   private static void slash(LocalPlayer player, int side) {
      if (ready[side] > 0 || growing != null) {
         return;
      }
      ready[side] = Nano.SLASH_INTERVAL;
      ready[1 - side] = Math.max(ready[1 - side], 4);
      NanoAnim.of(player).begin(side, 0.0F);
      PacketDistributor.sendToServer(new Nano.Blade(side));
   }

   @SubscribeEvent
   public static void tick(ClientTickEvent.Post event) {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (player == null || minecraft.isPaused()) {
         return;
      }
      boolean[] down = {minecraft.screen == null && minecraft.options.keyAttack.isDown(), minecraft.screen == null && minecraft.options.keyUse.isDown()};
      for (int side = 0; side < 2; side++) {
         ready[side] = Math.max(0, ready[side] - 1);
         held[side] = !down[side] ? 0 : held[side] > 0 ? held[side] + 1 : 0;
         HumanoidArm arm = side == Nano.LEFT ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
         if (growing == null && held[side] > HOLD && Nano.out(player, arm) && ready[side] <= Nano.SLASH_INTERVAL - HOLD) {
            growing = arm;
            grown = 0;
            PacketDistributor.sendToServer(new Nano.Blade(Nano.Blade.BEGIN));
         }
      }
      if (growing != null) {
         grown++;
         if (!Nano.out(player, growing)) {
            growing = null;
         } else if (!down[growing == HumanoidArm.LEFT ? 1 : 0]) {
            growing = null;
            float power = Nano.growth(grown - 1);
            if (power >= Nano.LEAST) {
               NanoAnim.of(player).begin(Nano.GREAT, power);
               ready[0] = ready[1] = Nano.GREAT_REST;
            }
            PacketDistributor.sendToServer(new Nano.Blade(Nano.Blade.RELEASE));
         }
      }
      if (dashing > 0) {
         dashing--;
         double speed = RetroConfig.get(RetroConfig.NANO_DASH_SPEED) * (dashing == 0 ? 0.3 : 1.0);
         player.setDeltaMovement(dashX * speed, player.onGround() ? player.getDeltaMovement().y : Math.max(-0.02, Math.min(0.12, player.getDeltaMovement().y)), dashZ * speed);
         player.fallDistance = 0.0F;
         player.hasImpulse = true;
      }
   }

   /** 누르고 있는 방향으로 흩어져 나간다. 할 수 없으면 false. */
   public static boolean dash(LocalPlayer player, double x, double z) {
      double length = Math.sqrt(x * x + z * z);
      if (!(length > 1.0E-4) || dashing > 0 || Nano.state(player).dashes() <= 0 || !Nano.canDash(player)) {
         return false;
      }
      dashX = x / length;
      dashZ = z / length;
      dashing = Nano.DASH_TICKS;
      double speed = RetroConfig.get(RetroConfig.NANO_DASH_SPEED);
      player.setDeltaMovement(dashX * speed, Math.max(0.0, player.getDeltaMovement().y), dashZ * speed);
      NanoAnim.of(player).scatter();
      PacketDistributor.sendToServer(new Nano.Dash((float)dashX, (float)dashZ));
      return true;
   }

   /** 1인칭에서 이 팔을 칼날이 맡고 있는가. */
   public static boolean shows(AbstractClientPlayer player, HumanoidArm side, float tick) {
      return NanoAnim.known(player) && NanoAnim.of(player).form(tick) > 0.0F && Nano.fits(player, side);
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
   public static void hand(RenderHandEvent event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || player.isInvisible() || !NanoAnim.known(player)) {
         return;
      }
      float tick = event.getPartialTick();
      NanoAnim anim = NanoAnim.of(player);
      if (anim.dash(tick) < NanoSwarm.LENGTH - 1.5F) {
         event.setCanceled(true);
         return;
      }
      if (event.getHand() == InteractionHand.MAIN_HAND) {
         arms(event, player, anim, tick);
         if (anim.hit(tick) < 13.0F && anim.part() == Nano.FRONT) {
            ChromePen pen = pen(event, player);
            NanoLayer.plate(pen, new Matrix4f().translation(0.0F, -8.5F, -11.0F).rotateX(0.5F), anim.hit(tick), player.tickCount + tick);
         }
      }
      HumanoidArm drawn = event.getHand() == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
      if (shows(player, drawn, tick)) {
         event.setCanceled(true);
      }
   }

   private static ChromePen pen(RenderHandEvent event, LocalPlayer player) {
      return new ChromePen(
         event.getPoseStack().last(), event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(ChromePen.TEXTURE)), event.getPackedLight(),
         OverlayTexture.NO_OVERLAY, ImplantPaint.colors(player, Retro.NANO_CORE)
      );
   }

   private static void arms(RenderHandEvent event, LocalPlayer player, NanoAnim anim, float tick) {
      HumanoidArm main = Nano.main(player);
      Shape great = anim.shape(player, main, tick);
      PlayerRenderer renderer = (PlayerRenderer)Minecraft.getInstance().getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(player);
      for (HumanoidArm side : HumanoidArm.values()) {
         if (!shows(player, side, tick)) {
            continue;
         }
         float s = side == HumanoidArm.RIGHT ? 1.0F : -1.0F;
         Matrix4f at = grip(player, anim, side, tick, Float.NaN);
         PoseStack stack = event.getPoseStack();
         stack.pushPose();
         stack.last().pose().mul(blocks(at));
         stack.last().normal().mul(new org.joml.Matrix3f(at).normal());
         stack.translate(s * 6.0F / 16.0F, -2.0F / 16.0F, 0.0F);
         if (side == HumanoidArm.RIGHT) {
            renderer.renderRightHand(stack, event.getMultiBufferSource(), event.getPackedLight(), player);
         } else {
            renderer.renderLeftHand(stack, event.getMultiBufferSource(), event.getPackedLight(), player);
         }
         stack.popPose();
         Shape shape = side == main ? great : anim.shape(player, side, tick);
         NanoBlade.draw(pen(event, player), at, 0.0F, shape, side == main ? null : grip(player, anim, main, tick, Float.NaN), great, player.tickCount + tick);
      }
      float time = anim.slash(tick);
      boolean chop = anim.kind() == Nano.GREAT;
      HumanoidArm side = chop ? main : anim.kind() == Nano.LEFT ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
      if (time < 7.5F && shows(player, side, tick)) {
         int[] colors = ImplantPaint.colors(player, Retro.NANO_CORE);
         ChromePen glow = new ChromePen(
            event.getPoseStack().last(), event.getMultiBufferSource().getBuffer(RenderType.eyes(ChromePen.TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, colors
         );
         NanoBlade.trail(glow, when -> grip(player, anim, side, tick, when), time, 0.8F, chop ? 3.0F : 3.8F, anim.shape(player, side, tick), colors[ImplantPaint.LIGHTS], chop ? 0.26F : 0.45F);
      }
   }

   private static Matrix4f blocks(Matrix4f pixels) {
      Matrix4f result = new Matrix4f(pixels);
      return result.setTranslation(pixels.m30() / 16.0F, pixels.m31() / 16.0F, pixels.m32() / 16.0F);
   }

   /** 화면 좌표(+x 오른쪽, +y 위, -z 앞, 16 = 1블록)에서의 팔. when 을 주면 그 시각의 베는 자세만 돌려준다. */
   private static Matrix4f grip(LocalPlayer player, NanoAnim anim, HumanoidArm side, float tick, float when) {
      float s = side == HumanoidArm.RIGHT ? 1.0F : -1.0F;
      boolean trace = !Float.isNaN(when);
      float raise = NanoAnim.ease(anim.form(tick) * 3.0F);
      float crawl = StrideAnim.weight(player, tick);
      float bob = crawl * Mth.sin((StrideAnim.gait(player, tick) + (s > 0.0F ? 0.0F : 0.5F)) * Mth.TWO_PI);
      float breath = Mth.sin((player.tickCount + tick) * 0.07F) * 0.12F;
      Vector3f wrist = new Vector3f(s * 8.6F, -7.6F + breath + bob * 0.6F - (1.0F - raise) * 9.0F, -10.5F);
      Quaternionf turn = NanoAnim.aim(new Vector3f(-s * 0.3F, 0.5F, -0.82F), new Vector3f(s * 0.85F, 0.45F, 0.15F));
      boolean both = Nano.fits(player, HumanoidArm.RIGHT) && Nano.fits(player, HumanoidArm.LEFT);
      boolean joins = side == Nano.main(player) || both;
      if (joins && anim.charging() >= 0) {
         float time = anim.charging() + tick;
         float shake = anim.shape(player, Nano.main(player), tick).solid() >= 1.0F ? 0.0F : 0.12F;
         float weight = NanoAnim.ease(time / 6.0F);
         if (side == Nano.main(player)) {
            // 칼끝을 앞으로 비스듬히 겨눈 채 자란다.
            blend(wrist, turn, new Vector3f(s * 7.0F + Mth.sin(time * 2.4F) * shake, -5.4F, -9.5F),
               NanoAnim.aim(new Vector3f(-s * 0.12F, 0.6F, -0.79F), new Vector3f(s * 0.95F, 0.28F, 0.05F)), weight);
         } else {
            // 다른 손은 칼자루 밑을 받친다.
            blend(wrist, turn, new Vector3f(-s * 3.4F, -7.6F, -9.0F),
               NanoAnim.aim(new Vector3f(-s * 0.72F, 0.42F, -0.55F), new Vector3f(0.0F, 0.8F, 0.6F)), weight);
         }
      } else if (joins && anim.kind() == Nano.GREAT) {
         float time = trace ? when : anim.slash(tick);
         float weight = trace ? 1.0F : NanoAnim.chopping(time);
         float t = Mth.clamp((time + 0.4F) / Nano.GREAT_LAND, 0.0F, 1.0F);
         float lift = Mth.lerp(t * t, 1.5F, -0.16F);
         blend(wrist, turn, new Vector3f(s * 4.5F, Mth.lerp(t * t, -1.5F, -6.2F), -9.0F),
            NanoAnim.aim(new Vector3f(-s * 0.18F, Mth.sin(lift), -Mth.cos(lift)), new Vector3f(0.0F, Mth.cos(lift), Mth.sin(lift))), weight);
      }
      // 한 팔이 베는 동안 다른 칼날은 아래로 비켜 준다.
      if (!trace && anim.charging() < 0 && anim.kind() == (side == HumanoidArm.LEFT ? Nano.RIGHT : Nano.LEFT)) {
         wrist.y -= 4.0F * NanoAnim.swinging(anim.slash(tick));
      }
      if (anim.charging() < 0 && anim.kind() == (side == HumanoidArm.LEFT ? Nano.LEFT : Nano.RIGHT)) {
         float time = trace ? when : anim.slash(tick);
         float weight = trace ? 1.0F : NanoAnim.swinging(time);
         float t = Mth.clamp((time + 0.6F) / 4.2F, 0.0F, 1.0F);
         float at = 1.0F - (1.0F - t) * (1.0F - t);
         float across = s * Mth.lerp(at, 1.0F, -0.85F);
         float lift = Mth.lerp(at, 0.8F, -0.1F);
         blend(wrist, turn, new Vector3f(s * Mth.lerp(at, 9.0F, 1.5F), Mth.lerp(at, 1.0F, -4.2F), -12.5F),
            NanoAnim.aim(new Vector3f(Mth.sin(across) * Mth.cos(lift), Mth.sin(lift), -Mth.cos(across) * Mth.cos(lift)), new Vector3f(-s * Mth.cos(across), -0.42F, -s * Mth.sin(across))), weight);
      }
      return new Matrix4f().translation(wrist).rotate(turn).scale(SCALE).translate(0.0F, -10.0F, 0.0F);
   }

   private static void blend(Vector3f wrist, Quaternionf turn, Vector3f place, Quaternionf goal, float weight) {
      wrist.lerp(place, weight);
      turn.slerp(goal, weight);
   }

   /** 대검이 땅을 치는 순간 화면이 짧게 울린다. */
   @SubscribeEvent
   public static void camera(ViewportEvent.ComputeCameraAngles event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || !NanoAnim.known(player) || NanoAnim.of(player).kind() != Nano.GREAT) {
         return;
      }
      float time = NanoAnim.of(player).slash((float)event.getPartialTick()) - Nano.GREAT_LAND;
      if (time > 0.0F && time < 7.0F) {
         float power = (1.0F - time / 7.0F) * (1.0F - time / 7.0F);
         event.setPitch(event.getPitch() + Mth.sin(time * 2.6F) * 1.6F * power);
         event.setRoll(event.getRoll() + Mth.cos(time * 2.1F) * 0.9F * power);
      }
   }
}
