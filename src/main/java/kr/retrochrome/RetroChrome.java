package kr.retrochrome;

import com.chromeware.cyberware.ImplantCooldowns;
import com.chromeware.cyberware.ImplantEffects;
import kr.retrochrome.strider.Strides;
import kr.retrochrome.tail.Tail;
import kr.retrochrome.jaw.Jaw;
import kr.retrochrome.nano.Nano;
import kr.retrochrome.nox.Blackwall;
import kr.retrochrome.nox.Nox;
import kr.retrochrome.shotgun.Shotgun;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(RetroChrome.ID)
public final class RetroChrome {
   public static final String ID = "retrochrome";
   private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
   private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
   public static final Map<Retro, DeferredItem<Item>> IMPLANTS = new EnumMap<>(Retro.class);

   static {
      for (Retro retro : Retro.values()) {
         IMPLANTS.put(retro, ITEMS.registerSimpleItem(retro.id, new Item.Properties().stacksTo(1)));
      }
      TABS.register("implants", () -> CreativeModeTab.builder()
         .title(Component.translatable("itemGroup.retrochrome"))
         .icon(() -> IMPLANTS.get(Retro.SYNAPTIC_ACCELERATOR).toStack())
         .displayItems((parameters, output) -> {
            // TaCZ 가 없으면 샷건과 녹스는 목록에도 조합법에도 나오지 않는다.
            IMPLANTS.forEach((retro, item) -> {
               if (!retro.arm() || Shotgun.available()) {
                  output.accept(item);
               }
            });
            if (Shotgun.available()) {
               output.accept(Nox.stack());
            }
         })
         .build());
   }

   public RetroChrome(IEventBus bus, ModContainer container) {
      ITEMS.register(bus);
      TABS.register(bus);
      Strides.register(bus);
      Tail.register(bus);
      Jaw.register(bus);
      Shotgun.register(bus);
      Nano.register(bus);
      Blackwall.register(bus);
      if (Shotgun.available()) {
         Nox.register();
      }
      container.registerConfig(ModConfig.Type.SERVER, RetroConfig.SPEC);
      bus.addListener(RetroChrome::setup);
      bus.addListener(RetroChrome::payloads);
   }

   public static ResourceLocation id(String path) {
      return ResourceLocation.fromNamespaceAndPath(ID, path);
   }

   private static void setup(FMLCommonSetupEvent event) {
      // 원작의 재사용 대기 목록에 넣어 두면 퀀텀 튜너·액솔로틀이 이 대기 시간도 줄여 준다.
      event.enqueueWork(() -> ImplantCooldowns.register(
         id(Retro.SYNAPTIC_ACCELERATOR.id),
         RetroConfig.ACCELERATOR_COOLDOWN.getDefault().intValue() * 20,
         Retro.SYNAPTIC_ACCELERATOR::installed,
         player -> ImplantEffects.state(player).clock(SynapticAccelerator.COOLDOWN),
         (player, ticks) -> ImplantEffects.clock(
            player, SynapticAccelerator.COOLDOWN, Math.max(0, ImplantEffects.state(player).clock(SynapticAccelerator.COOLDOWN) - ticks)
         ),
         true
      ));
   }

   private static void payloads(RegisterPayloadHandlersEvent event) {
      PayloadRegistrar registrar = event.registrar("8");
      Strides.payloads(registrar);
      Tail.payloads(registrar);
      Jaw.payloads(registrar);
      Shotgun.payloads(registrar);
      Nano.payloads(registrar);
      registrar.playToServer(AirDodge.Request.TYPE, AirDodge.Request.CODEC, (request, context) -> {
         if (context.player() instanceof ServerPlayer player) {
            AirDodge.serve(player, request);
         }
      });
   }
}
