package kr.soundwave;

import java.util.List;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

/** 사운드 웨이브: 심포니 오브 디스트럭션 */
public class SoundwaveMod implements ModInitializer {
	public static final String MOD_ID = "soundwave";

	public static Item DISTORTION_GUITAR;
	public static Item HEAVY_BASS;
	/** 음파 구슬·충격파 고리 연출에만 쓰는 숨은 아이템 (크리에이티브 탭에 없음) */
	public static Item RESONANCE_WAVE;
	/** 크리에이티브 탭의 구역 배너·빈칸 자리 (보이지 않는 표시용, TabSections) */
	public static Item TAB_SECTION;
	public static ItemGroup ITEM_GROUP;

	public static final RegistryKey<ItemGroup> GROUP = RegistryKey.of(RegistryKeys.ITEM_GROUP, id("soundwave"));

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}

	private static Item register(String name, java.util.function.Function<Item.Settings, Item> factory,
			Item.Settings settings) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id(name));
		return Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
	}

	@Override
	public void onInitialize() {
		// 내구도를 주지 않으므로 부서지지 않는다.
		DISTORTION_GUITAR = register("distortion_guitar", DistortionGuitarItem::new,
				new Item.Settings().maxCount(1).rarity(Rarity.EPIC));
		HEAVY_BASS = register("heavy_bass", HeavyBassItem::new, new Item.Settings().maxCount(1).rarity(Rarity.EPIC));
		RESONANCE_WAVE = register("resonance_wave", Item::new, new Item.Settings().maxCount(1));
		TAB_SECTION = register("tab_section", Item::new, new Item.Settings());
		GuitarSounds.register();
		BassSounds.register();

		// 악기마다 배너가 달린 구역으로 나눈 탭 (TabSections)
		ITEM_GROUP = Registry.register(Registries.ITEM_GROUP, GROUP, FabricItemGroup.builder()
				.displayName(Text.translatable("itemGroup.soundwave.soundwave"))
				.icon(() -> new ItemStack(DISTORTION_GUITAR))
				.entries((context, entries) -> TabSections.fill(entries))
				.build());

		PayloadTypeRegistry.playC2S().register(ChordPayload.ID, ChordPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SoloPayload.ID, SoloPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ModePayload.ID, ModePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(InspectPayload.ID, InspectPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GuitarAnimPayload.ID, GuitarAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GuitarStatePayload.ID, GuitarStatePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChordPayload.ID,
				(payload, context) -> {
					if (BassSkills.holding(context.player())) {
						BassSkills.groove(context.player().getServerWorld(), context.player());
					} else {
						GuitarSkills.chord(context.player().getServerWorld(), context.player());
					}
				});
		ServerPlayNetworking.registerGlobalReceiver(InspectPayload.ID,
				(payload, context) -> Inspect.start(context.player().getServerWorld(), context.player()));
		ServerPlayNetworking.registerGlobalReceiver(ModePayload.ID,
				(payload, context) -> {
					if (BassSkills.holding(context.player())) {
						BassSkills.toggleMode(context.player().getServerWorld(), context.player());
					} else {
						GuitarSkills.toggleMode(context.player().getServerWorld(), context.player());
					}
				});
		ServerPlayNetworking.registerGlobalReceiver(SoloPayload.ID,
				(payload, context) -> {
					if (BassSkills.holding(context.player())) {
						BassSolo.start(context.player().getServerWorld(), context.player());
					} else {
						OverdriveSolo.start(context.player().getServerWorld(), context.player());
					}
				});

		WaveFx.register();
		Resonance.register();
		GuitarSkills.register();
		OverdriveSolo.register();
		Inspect.register();
		Vibration.register();
		BassSkills.register();
		BassSolo.register();
		kr.soundwave.party.Party.register();
	}
}
