package kr.retrochrome.client.shotgun;

import com.chromeware.client.netrunning.Scanner;
import com.mojang.blaze3d.vertex.PoseStack;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.client.strider.StrideAnim;
import kr.retrochrome.shotgun.Shotgun;
import kr.retrochrome.shotgun.Shotgun.Barrel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import com.mojang.math.Axis;

/** 좌클릭은 오른팔, 우클릭은 왼팔. 샷건을 편 팔의 클릭만 가로챈다. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class ShotgunControl {
   private static final boolean[] HELD = new boolean[2];
   private static float climb;
   private static float settle;
   private static float sway;

   private ShotgunControl() {
   }

   public static void reset() {
      HELD[0] = HELD[1] = false;
      climb = settle = sway = 0.0F;
   }

   /** 이 클릭이 샷건 발사인가. 질주, 꼬리, 턱은 이런 클릭을 못 본 척한다. */
   public static boolean owns(LocalPlayer player, InputEvent.InteractionKeyMappingTriggered event) {
      return event.isAttack() && Shotgun.out(player, HumanoidArm.RIGHT) || event.isUseItem() && Shotgun.out(player, HumanoidArm.LEFT);
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public static void click(InputEvent.InteractionKeyMappingTriggered event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || player.isSpectator() || Scanner.active() || !owns(player, event)) {
         return;
      }
      event.setCanceled(true);
      event.setSwingHand(false);
      HumanoidArm side = event.isAttack() ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
      if (!HELD[side.ordinal()]) {
         HELD[side.ordinal()] = true;
         fire(player, side);
      }
   }

   private static void fire(LocalPlayer player, HumanoidArm side) {
      Barrel barrel = Shotgun.barrel(player, side);
      ShotgunAnim anim = ShotgunAnim.of(player, side);
      if (barrel.loading() >= 0L || barrel.shells() <= 0 || !anim.ready()) {
         return;
      }
      anim.kick();
      PacketDistributor.sendToServer(new Shotgun.Request(side == HumanoidArm.LEFT));
      TaczSound.shoot(player);
      // 쇼티 샷건처럼 3.5도 튀었다가 조금 내려온다.
      climb += 3.5F;
      settle += 1.15F;
      sway += side == HumanoidArm.RIGHT ? 1.5F : -1.5F;
   }

   @SubscribeEvent
   public static void tick(ClientTickEvent.Post event) {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (!minecraft.options.keyAttack.isDown()) {
         HELD[HumanoidArm.RIGHT.ordinal()] = false;
      }
      if (!minecraft.options.keyUse.isDown()) {
         HELD[HumanoidArm.LEFT.ordinal()] = false;
      }
      if (player == null) {
         climb = settle = sway = 0.0F;
         return;
      }
      float up = Math.min(climb, Math.max(0.3F, climb * 0.55F));
      climb -= up;
      float down = climb > 0.0F ? 0.0F : Math.min(settle, Math.max(0.05F, settle * 0.25F));
      settle -= down;
      float turn = sway * 0.5F;
      sway = Math.abs(sway) < 0.05F ? 0.0F : sway - turn;
      if (up != 0.0F || down != 0.0F || turn != 0.0F) {
         player.setXRot(Mth.clamp(player.getXRot() - up + down, -90.0F, 90.0F));
         player.setYRot(player.getYRot() + turn);
      }
   }

   /** 1인칭에서 이 팔을 샷건이 맡고 있는가. */
   public static boolean shows(AbstractClientPlayer player, HumanoidArm side, float tick) {
      return ShotgunAnim.wears(player, side) && ShotgunAnim.of(player, side).out(tick) > 0.02F;
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
   public static void hand(RenderHandEvent event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || !Shotgun.installed(player) || player.isInvisible()) {
         return;
      }
      float tick = event.getPartialTick();
      if (event.getHand() == InteractionHand.MAIN_HAND) {
         for (HumanoidArm side : HumanoidArm.values()) {
            if (shows(player, side, tick)) {
               arm(event, player, side, tick);
            }
         }
      }
      HumanoidArm drawn = event.getHand() == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
      if (shows(player, drawn, tick)) {
         event.setCanceled(true);
      }
   }

   private static void arm(RenderHandEvent event, LocalPlayer player, HumanoidArm side, float tick) {
      ShotgunAnim anim = ShotgunAnim.of(player, side);
      float s = side == HumanoidArm.RIGHT ? 1.0F : -1.0F;
      float out = anim.out(tick);
      float kick = anim.recoil(tick);
      float load = anim.load(tick);
      float tilt = load < 0.0F ? 0.0F : ShotgunAnim.ease(load / 0.12F) * (1.0F - ShotgunAnim.ease((load - 0.84F) / 0.14F));
      float crawl = StrideAnim.weight(player, tick);
      float bob = crawl * Mth.sin((StrideAnim.gait(player, tick) + (s > 0.0F ? 0.0F : 0.5F)) * Mth.TWO_PI);
      PoseStack stack = event.getPoseStack();
      stack.pushPose();
      stack.translate(s * (0.5F - tilt * 0.08F), -0.5F - (1.0F - out) * 0.6F + bob * 0.03F + tilt * 0.02F, -0.3F + kick * 0.16F);
      stack.scale(0.8F, 0.8F, 0.8F);
      stack.mulPose(Axis.XP.rotationDegrees(-86.0F + kick * 11.0F + tilt * 10.0F));
      stack.mulPose(Axis.ZP.rotationDegrees(s * 5.0F));
      stack.mulPose(Axis.YP.rotationDegrees(180.0F - s * tilt * 30.0F));
      stack.translate(s * 6.0F / 16.0F, -2.0F / 16.0F, 0.0F);
      PlayerRenderer renderer = (PlayerRenderer)Minecraft.getInstance().getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(player);
      if (side == HumanoidArm.RIGHT) {
         renderer.renderRightHand(stack, event.getMultiBufferSource(), event.getPackedLight(), player);
      } else {
         renderer.renderLeftHand(stack, event.getMultiBufferSource(), event.getPackedLight(), player);
      }
      Matrix4f frame = new Matrix4f().translation(s * -5.0F, 2.0F, 0.0F);
      ShotgunLayer.render(stack, event.getMultiBufferSource(), event.getPackedLight(), OverlayTexture.NO_OVERLAY, player, side, frame, tick);
      stack.popPose();
   }

   /** 조준점 양옆에 남은 탄 두 칸. 급탄 중에는 차오르는 막대가 된다. */
   @SubscribeEvent
   public static void hud(RenderGuiLayerEvent.Post event) {
      Minecraft minecraft = Minecraft.getInstance();
      LocalPlayer player = minecraft.player;
      if (!event.getName().equals(VanillaGuiLayers.CROSSHAIR) || player == null || minecraft.options.hideGui || !minecraft.options.getCameraType().isFirstPerson()) {
         return;
      }
      float tick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
      GuiGraphics g = event.getGuiGraphics();
      for (HumanoidArm side : HumanoidArm.values()) {
         if (!Shotgun.out(player, side)) {
            continue;
         }
         int x = g.guiWidth() / 2 + (side == HumanoidArm.RIGHT ? 12 : -15);
         int y = g.guiHeight() / 2 - 5;
         float load = ShotgunAnim.of(player, side).load(tick);
         int shells = Shotgun.barrel(player, side).shells();
         for (int i = 0; i < Shotgun.SHELLS; i++) {
            int top = y + (1 - i) * 6;
            g.fill(x - 1, top - 1, x + 4, top + 5, 0x60000000);
            if (load >= 0.0F) {
               int fill = Math.round(Mth.clamp(load * 2.0F - i, 0.0F, 1.0F) * 4.0F);
               g.fill(x, top + 4 - fill, x + 3, top + 4, 0xB0FFFFFF);
            } else {
               g.fill(x, top, x + 3, top + 4, i < shells ? 0xE0FFFFFF : 0x30FFFFFF);
            }
         }
      }
   }
}
