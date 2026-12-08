package kr.soundwave;

import java.util.List;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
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
	public static Item FULL_DRUM_KIT;
	/** 펼친 드럼 세트의 의자 (DrumSeatEntity) */
	public static EntityType<DrumSeatEntity> DRUM_SEAT;
	public static Item STAGE_SYNTH;
	/** 펼친 스테이지 신디사이저 앞자리 (SynthStandEntity) */
	public static EntityType<SynthStandEntity> SYNTH_STAND;
	public static Item CONCERT_VIOLIN;
	public static Item ALTO_SAXOPHONE;
	public static Item DJ_CONTROLLER;
	/** 펼친 DJ 컨트롤러 앞자리 (DjStandEntity) */
	public static EntityType<DjStandEntity> DJ_STAND;
	public static Item VOCAL_MIC;
	/** 세운 마이크 스탠드 앞자리 (VocalStandEntity) */
	public static EntityType<VocalStandEntity> VOCAL_STAND;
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
		FULL_DRUM_KIT = register("full_drum_kit", FullDrumKitItem::new, new Item.Settings().maxCount(1).rarity(Rarity.EPIC));
		RegistryKey<EntityType<?>> seatKey = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("drum_seat"));
		DRUM_SEAT = Registry.register(Registries.ENTITY_TYPE, seatKey,
				EntityType.Builder.<DrumSeatEntity>create(DrumSeatEntity::new, SpawnGroup.MISC).dimensions(0.6F, 0.4F)
						.disableSummon().maxTrackingRange(10).build(seatKey));
		STAGE_SYNTH = register("stage_synth", StageSynthItem::new, new Item.Settings().maxCount(1).rarity(Rarity.EPIC));
		RegistryKey<EntityType<?>> standKey = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("synth_stand"));
		SYNTH_STAND = Registry.register(Registries.ENTITY_TYPE, standKey,
				EntityType.Builder.<SynthStandEntity>create(SynthStandEntity::new, SpawnGroup.MISC).dimensions(0.6F, 0.4F)
						.disableSummon().maxTrackingRange(10).build(standKey));
		CONCERT_VIOLIN = register("concert_violin", ConcertViolinItem::new, new Item.Settings().maxCount(1).rarity(Rarity.EPIC));
		ALTO_SAXOPHONE = register("alto_saxophone", AltoSaxophoneItem::new, new Item.Settings().maxCount(1).rarity(Rarity.EPIC));
		DJ_CONTROLLER = register("dj_controller", DjControllerItem::new, new Item.Settings().maxCount(1).rarity(Rarity.EPIC));
		RegistryKey<EntityType<?>> djKey = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("dj_stand"));
		DJ_STAND = Registry.register(Registries.ENTITY_TYPE, djKey,
				EntityType.Builder.<DjStandEntity>create(DjStandEntity::new, SpawnGroup.MISC).dimensions(0.6F, 0.4F)
						.disableSummon().maxTrackingRange(10).build(djKey));
		VOCAL_MIC = register("vocal_mic", VocalMicItem::new, new Item.Settings().maxCount(1).rarity(Rarity.EPIC));
		RegistryKey<EntityType<?>> vocalKey = RegistryKey.of(RegistryKeys.ENTITY_TYPE, id("vocal_stand"));
		VOCAL_STAND = Registry.register(Registries.ENTITY_TYPE, vocalKey,
				EntityType.Builder.<VocalStandEntity>create(VocalStandEntity::new, SpawnGroup.MISC).dimensions(0.6F, 0.4F)
						.disableSummon().maxTrackingRange(10).build(vocalKey));
		RESONANCE_WAVE = register("resonance_wave", Item::new, new Item.Settings().maxCount(1));
		TAB_SECTION = register("tab_section", Item::new, new Item.Settings());
		GuitarSounds.register();
		BassSounds.register();
		DrumSounds.register();
		SynthSounds.register();
		ViolinSounds.register();
		AltoSaxSounds.register();
		DjSounds.register();
		VocalSounds.register();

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
		PayloadTypeRegistry.playC2S().register(DrumRetractPayload.ID, DrumRetractPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GuitarAnimPayload.ID, GuitarAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GuitarStatePayload.ID, GuitarStatePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChordPayload.ID,
				(payload, context) -> {
					if (VocalSkills.holding(context.player())) {
						VocalSkills.note(context.player().getServerWorld(), context.player());
					} else if (DjSkills.holding(context.player())) {
						DjSkills.note(context.player().getServerWorld(), context.player());
					} else if (AltoSaxSkills.holding(context.player())) {
						AltoSaxSkills.staccato(context.player().getServerWorld(), context.player());
					} else if (ViolinSkills.holding(context.player())) {
						ViolinSkills.spiccato(context.player().getServerWorld(), context.player());
					} else if (SynthSkills.holding(context.player())) {
						SynthSkills.note(context.player().getServerWorld(), context.player());
					} else if (DrumSkills.holding(context.player())) {
						DrumSkills.beat(context.player().getServerWorld(), context.player());
					} else if (BassSkills.holding(context.player())) {
						BassSkills.groove(context.player().getServerWorld(), context.player());
					} else {
						GuitarSkills.chord(context.player().getServerWorld(), context.player());
					}
				});
		ServerPlayNetworking.registerGlobalReceiver(DrumRetractPayload.ID,
				(payload, context) -> {
					if (!DrumSkills.retract(context.player().getServerWorld(), context.player())
							&& !SynthSkills.retract(context.player().getServerWorld(), context.player())
							&& !DjSkills.retract(context.player().getServerWorld(), context.player())) {
						VocalSkills.retract(context.player().getServerWorld(), context.player());
					}
				});
		ServerPlayNetworking.registerGlobalReceiver(InspectPayload.ID,
				(payload, context) -> Inspect.start(context.player().getServerWorld(), context.player()));
		ServerPlayNetworking.registerGlobalReceiver(ModePayload.ID,
				(payload, context) -> {
					if (VocalSkills.holding(context.player())) {
						VocalSkills.toggleMode(context.player().getServerWorld(), context.player());
					} else if (DjSkills.holding(context.player())) {
						DjSkills.toggleMode(context.player().getServerWorld(), context.player());
					} else if (AltoSaxSkills.holding(context.player())) {
						AltoSaxSkills.toggleMode(context.player().getServerWorld(), context.player());
					} else if (ViolinSkills.holding(context.player())) {
						ViolinSkills.toggleMode(context.player().getServerWorld(), context.player());
					} else if (SynthSkills.holding(context.player())) {
						SynthSkills.toggleMode(context.player().getServerWorld(), context.player());
					} else if (DrumSkills.holding(context.player())) {
						DrumSkills.toggleMode(context.player().getServerWorld(), context.player());
					} else if (BassSkills.holding(context.player())) {
						BassSkills.toggleMode(context.player().getServerWorld(), context.player());
					} else {
						GuitarSkills.toggleMode(context.player().getServerWorld(), context.player());
					}
				});
		ServerPlayNetworking.registerGlobalReceiver(SoloPayload.ID,
				(payload, context) -> {
					if (VocalSkills.holding(context.player())) {
						VocalSolo.start(context.player().getServerWorld(), context.player());
					} else if (DjSkills.holding(context.player())) {
						DjSolo.start(context.player().getServerWorld(), context.player());
					} else if (AltoSaxSkills.holding(context.player())) {
						AltoSaxSolo.start(context.player().getServerWorld(), context.player());
					} else if (ViolinSkills.holding(context.player())) {
						ViolinSolo.start(context.player().getServerWorld(), context.player());
					} else if (SynthSkills.holding(context.player())) {
						SynthSolo.start(context.player().getServerWorld(), context.player());
					} else if (DrumSkills.holding(context.player())) {
						DrumSolo.start(context.player().getServerWorld(), context.player());
					} else if (BassSkills.holding(context.player())) {
						BassSolo.start(context.player().getServerWorld(), context.player());
					} else {
						OverdriveSolo.start(context.player().getServerWorld(), context.player());
					}
				});

		WaveFx.register();
		Instruments.register();
		Resonance.register();
		GuitarSkills.register();
		OverdriveSolo.register();
		Inspect.register();
		Vibration.register();
		BassSkills.register();
		BassSolo.register();
		DrumSkills.register();
		DrumSolo.register();
		SynthSkills.register();
		SynthSolo.register();
		ViolinSkills.register();
		ViolinSolo.register();
		AltoSaxSkills.register();
		AltoSaxSolo.register();
		DjSkills.register();
		DjSolo.register();
		VocalSkills.register();
		VocalSolo.register();
		kr.soundwave.party.Party.register();
	}
}
