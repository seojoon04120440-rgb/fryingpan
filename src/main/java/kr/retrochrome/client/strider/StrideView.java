package kr.retrochrome.client.strider;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.client.nano.NanoControl;
import kr.retrochrome.client.nano.NanoSwarm;
import kr.retrochrome.client.shotgun.ShotgunControl;
import kr.retrochrome.strider.Strides;
import net.minecraft.world.entity.HumanoidArm;
import kr.retrochrome.strider.Strides.Mode;
import kr.retrochrome.strider.Strides.State;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** 1인칭: 손에 든 것 대신 땅을 짚는 두 팔이 보이고, 벽에서는 화면이 살짝 기운다. */
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class StrideView {
   private static float roll;

   private StrideView() {
   }

   @SubscribeEvent
   public static void hands(RenderHandEvent event) {
      LocalPlayer player = Minecraft.getInstance().player;
      float tick = event.getPartialTick();
      float weight = player == null ? 0.0F : StrideAnim.weight(player, tick);
      if (weight < 0.35F) {
         return;
      }
      event.setCanceled(true);
      if (event.getHand() != InteractionHand.MAIN_HAND || player.isInvisible()) {
         return;
      }
      float show = (weight - 0.35F) / 0.65F;
      float cycle = StrideAnim.phase(player, tick);
      float leap = StrideAnim.leap(player, tick);
      float grip = StrideAnim.pounce(player, tick);
      PlayerRenderer renderer = (PlayerRenderer)Minecraft.getInstance().getEntityRenderDispatcher().<net.minecraft.client.player.AbstractClientPlayer>getRenderer(player);
      for (float side : new float[]{1.0F, -1.0F}) {
         if (ShotgunControl.shows(player, side > 0.0F ? HumanoidArm.RIGHT : HumanoidArm.LEFT, tick)
            || NanoControl.shows(player, side > 0.0F ? HumanoidArm.RIGHT : HumanoidArm.LEFT, tick) || NanoSwarm.scattered(player, tick)) {
            continue;
         }
         float turn = (cycle + (side > 0.0F ? 0.63F : 0.5F)) * Mth.TWO_PI;
         float reach = Mth.cos(turn) * 0.28F * (1.0F - leap);
         float lift = Math.max(0.0F, Mth.sin(turn)) * 0.16F * (1.0F - leap);
         float cut = 0.0F;
         if (grip > 0.0F) {
            float time = StrideAnim.slash(player, tick) / (Strides.SLASH_INTERVAL * 2.0F) + (side > 0.0F ? 0.0F : 0.5F);
            cut = Mth.sin(time * Mth.TWO_PI) * grip;
         }
         PoseStack stack = event.getPoseStack();
         stack.pushPose();
         stack.translate(side * (0.5F - 0.12F * leap - 0.18F * cut), -0.78F + lift + 0.2F * leap + 0.28F * cut - (1.0F - show) * 0.8F, -0.82F - reach - 0.12F * leap);
         stack.mulPose(Axis.YP.rotationDegrees(side * 45.0F));
         stack.mulPose(Axis.XP.rotationDegrees(-12.0F + reach * 40.0F - cut * 25.0F));
         stack.translate(-side, 3.6F, 3.5F);
         stack.mulPose(Axis.ZP.rotationDegrees(side * 120.0F));
         stack.mulPose(Axis.XP.rotationDegrees(200.0F));
         stack.mulPose(Axis.YP.rotationDegrees(side * -135.0F));
         stack.translate(side * 5.6F, 0.0F, 0.0F);
         if (side > 0.0F) {
            renderer.renderRightHand(stack, event.getMultiBufferSource(), event.getPackedLight(), player);
         } else {
            renderer.renderLeftHand(stack, event.getMultiBufferSource(), event.getPackedLight(), player);
         }
         stack.popPose();
      }
   }

   /** 빨라진 만큼 시야가 심하게 넓어지지 않게 한다. */
   @SubscribeEvent
   public static void fov(ComputeFovModifierEvent event) {
      if (Strides.mode(event.getPlayer()) != Mode.NONE) {
         event.setNewFovModifier(Math.min(event.getNewFovModifier(), 1.2F));
      }
   }

   @SubscribeEvent
   public static void camera(ViewportEvent.ComputeCameraAngles event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null || event.getCamera().isDetached() || event.getCamera().getEntity() != player) {
         roll = 0.0F;
         return;
      }
      float tick = (float)event.getPartialTick();
      float goal = -StrideAnim.lean(player, tick) * 9.0F;
      State state = StrideControl.state();
      if (state.mode() == Mode.WALL && state.wall() >= 0) {
         Direction side = Direction.from2DDataValue(state.wall());
         Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot());
         // 벽이 오른쪽이면 왼쪽으로 기운다.
         goal = (float)(look.x * side.getStepZ() - look.z * side.getStepX()) * -10.0F;
      }
      roll += (goal - roll) * Math.min(1.0F, 0.12F * Minecraft.getInstance().getTimer().getRealtimeDeltaTicks() * 3.0F);
      if (Math.abs(roll) > 0.02F) {
         event.setRoll(event.getRoll() + roll);
      }
   }
}
