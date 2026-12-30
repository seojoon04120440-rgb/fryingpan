package kr.retrochrome.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import kr.retrochrome.AirDodge;
import kr.retrochrome.Retro;
import kr.retrochrome.RetroChrome;
import kr.retrochrome.RetroConfig;
import kr.retrochrome.client.strider.StrideControl;
import kr.retrochrome.client.strider.StriderLegs;
import kr.retrochrome.client.tail.TailLayer;
import kr.retrochrome.client.jaw.JawLayer;
import kr.retrochrome.client.jaw.JawAnim;
import kr.retrochrome.client.nano.NanoAnim;
import kr.retrochrome.client.nano.NanoControl;
import kr.retrochrome.client.shotgun.ShotgunAnim;
import kr.retrochrome.client.shotgun.ShotgunControl;
import kr.retrochrome.client.strider.StrideAnim;
import kr.retrochrome.client.tail.TailAnim;
import kr.retrochrome.client.nano.NanoLayer;
import kr.retrochrome.client.shotgun.ShotgunLayer;
import kr.retrochrome.strider.Strides;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.phys.Vec2;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@Mod(value = RetroChrome.ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = RetroChrome.ID, value = Dist.CLIENT)
public final class RetroClient {
   public static final KeyMapping DODGE = new KeyMapping(
      "key.retrochrome.air_dodge", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, "key.categories.retrochrome"
   );

   public RetroClient(IEventBus bus, ModContainer container) {
      bus.addListener((RegisterKeyMappingsEvent event) -> event.register(DODGE));
      bus.addListener((EntityRenderersEvent.AddLayers event) -> {
         for (PlayerSkin.Model model : event.getSkins()) {
            if (event.getSkin(model) instanceof PlayerRenderer renderer) {
               renderer.addLayer(new StriderLegs(renderer));
               renderer.addLayer(new TailLayer(renderer));
               renderer.addLayer(new JawLayer(renderer));
               renderer.addLayer(new ShotgunLayer(renderer));
               renderer.addLayer(new NanoLayer(renderer));
            }
         }
      });
      Strides.local = StrideControl::of;
   }

   /** 월드를 나가거나 되살아나면 화면 쪽 기록을 지운다. 다른 서버의 같은 번호 플레이어에게 옮겨붙지 않게 한다. */
   @SubscribeEvent
   public static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
      forget();
   }

   @SubscribeEvent
   public static void respawn(ClientPlayerNetworkEvent.Clone event) {
      forget();
      AirDodge.forget(event.getOldPlayer());
   }

   private static void forget() {
      StrideAnim.forget();
      TailAnim.forget();
      JawAnim.forget();
      ShotgunAnim.forget();
      NanoAnim.forget();
      NanoControl.reset();
      ShotgunControl.reset();
   }

   @SubscribeEvent
   public static void tick(ClientTickEvent.Post event) {
      Minecraft minecraft = Minecraft.getInstance();
      boolean pressed = false;
      while (DODGE.consumeClick()) {
         pressed = true;
      }
      if (pressed && minecraft.player != null && minecraft.screen == null && !minecraft.isPaused()) {
         dodge(minecraft.player);
      }
   }

   /** 누르고 있는 방향으로, 아무것도 누르지 않았으면 보는 방향으로. */
   public static boolean dodge(LocalPlayer player) {
      Vec2 input = player.input.getMoveVector();
      float left = input.x;
      float forward = input.y;
      if (left == 0.0F && forward == 0.0F) {
         forward = 1.0F;
      }
      double yaw = Math.toRadians(player.getYRot());
      double x = left * Math.cos(yaw) - forward * Math.sin(yaw);
      double z = forward * Math.cos(yaw) + left * Math.sin(yaw);
      // 나노 코어의 대시가 먼저다. 횟수가 떨어졌으면 기동 시스템의 공중 회피가 이어받는다.
      if (NanoControl.dash(player, x, z)) {
         return true;
      }
      if (!AirDodge.dodge(player, x, z)) {
         return false;
      }
      PacketDistributor.sendToServer(new AirDodge.Request((float)x, (float)z));
      return true;
   }

   @SubscribeEvent
   public static void tooltip(ItemTooltipEvent event) {
      Retro retro = Retro.of(event.getItemStack());
      if (retro == null) {
         return;
      }
      List<Component> added = new ArrayList<>();
      added.add(Component.translatable("tooltip.retrochrome.kind." + retro.category.key).withStyle(ChatFormatting.DARK_GRAY));
      added.add(Component.empty());
      Object[] values = values(retro);
      for (int line = 1; Language.getInstance().has("tooltip.retrochrome." + retro.id + "." + line); line++) {
         added.add(Component.translatable("tooltip.retrochrome." + retro.id + "." + line, values).withStyle(ChatFormatting.GRAY));
      }
      added.add(Component.empty());
      if (retro == Retro.SYNAPTIC_ACCELERATOR) {
         added.add(Component.translatable("tooltip.retrochrome.cooldown", bad(number(RetroConfig.get(RetroConfig.ACCELERATOR_COOLDOWN))))
            .withStyle(ChatFormatting.GRAY));
      }
      added.add(Component.translatable("tooltip.retrochrome.capacity", bad(String.valueOf(retro.capacity()))).withStyle(ChatFormatting.GRAY));
      event.getToolTip().addAll(Math.min(1, event.getToolTip().size()), added);
   }

   private static Object[] values(Retro retro) {
      return switch (retro) {
         case KERENZIKOV_BOOST_SYSTEM -> new Object[]{good(number(RetroConfig.get(RetroConfig.BOOST_SLOWDOWN)))};
         case NANORELAYS -> new Object[]{good(percent(RetroConfig.RELAY_DURATION))};
         case SYNAPTIC_ACCELERATOR -> new Object[]{
            good(number(RetroConfig.get(RetroConfig.ACCELERATOR_SLOWDOWN))), good(number(RetroConfig.get(RetroConfig.ACCELERATOR_SECONDS)))
         };
         case MANEUVERING_SYSTEM -> new Object[]{
            DODGE.getTranslatedKeyMessage().copy().withStyle(ChatFormatting.BLUE), good(number(RetroConfig.get(RetroConfig.DASH_IMMUNITY)))
         };
         case METABOLIC_EDITOR -> new Object[]{good(number(RetroConfig.get(RetroConfig.POISON_HEAL)))};
         case SYN_LUNGS -> new Object[]{good(percent(RetroConfig.LUNG_HUNGER)), good(number(RetroConfig.get(RetroConfig.LUNG_BREATH)))};
         case HEAT_CONVERTER -> new Object[]{good(percent(RetroConfig.HEAT_DAMAGE))};
         case INDUCTOR -> new Object[]{good(percent(RetroConfig.INDUCTOR_ARMOR)), good(number(RetroConfig.get(RetroConfig.INDUCTOR_SECONDS)))};
         case MANTID_STRIDERS -> new Object[]{good(percent(RetroConfig.GALLOP_MAX)), good(number(RetroConfig.get(RetroConfig.POUNCE_DAMAGE)))};
         case NANO_CORE -> new Object[]{
            DODGE.getTranslatedKeyMessage().copy().withStyle(ChatFormatting.BLUE), good(percent(RetroConfig.NANO_GUARD)), good(number(RetroConfig.get(RetroConfig.NANO_DAMAGE))),
            good(number(RetroConfig.get(RetroConfig.NANO_GREAT_DAMAGE)))
         };
         case ARM_SHOTGUN -> new Object[]{number(RetroConfig.get(RetroConfig.SHOTGUN_LOAD))};
         case HOLO_MANDIBLES -> new Object[]{
            good(number(RetroConfig.get(RetroConfig.JAW_DAMAGE))), good(number(RetroConfig.get(RetroConfig.JAW_CRUSH_SECONDS))), number(RetroConfig.get(RetroConfig.JAW_COOLDOWN))
         };
         case SCORPION_TAIL -> new Object[]{
            good(number(RetroConfig.get(RetroConfig.STAB_DAMAGE))), good(number(RetroConfig.get(RetroConfig.STING_DAMAGE))),
            good(number(RetroConfig.get(RetroConfig.VENOM_SECONDS))), good(number(RetroConfig.get(RetroConfig.VENOM_DAMAGE)))
         };
      };
   }

   private static String percent(net.neoforged.neoforge.common.ModConfigSpec.DoubleValue value) {
      return number(RetroConfig.get(value) * 100.0);
   }

   private static String number(Number value) {
      return BigDecimal.valueOf(value.doubleValue()).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
   }

   private static MutableComponent good(String text) {
      return Component.literal(text).withStyle(ChatFormatting.GREEN);
   }

   private static MutableComponent bad(String text) {
      return Component.literal(text).withStyle(ChatFormatting.RED);
   }
}
