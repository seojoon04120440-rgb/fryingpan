package kr.fryingpan;

import java.util.List;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

public class FryingPanMod implements ModInitializer {
	public static final String MOD_ID = "fryingpan";

	public static Item FRYING_PAN;
	public static Item ROLLING_PIN;
	public static Item CULINARY_TORCH;
	public static Item HAND_MIXER;
	public static Item KITCHEN_TONGS;
	public static Item RUBBER_GLOVES;
	public static Item CHINESE_CLEAVER;
	public static Item INDUCTION;
	public static Item SAUCE_BOTTLES;
	public static Item MEAT_TENDERIZER;
	public static Item TOASTER_LAUNCHER;
	public static Item KITCHEN_SHEARS;
	public static Item MICROWAVE_CANNON;
	public static Item CHEESE_GRATER;
	public static Item MEAT_HOOK;
	public static Item PIZZA_CUTTER;
	public static Item KNIFE_BLOCK;
	public static Item WOK_BURNER;
	public static Item PIZZA_WHEEL;
	public static Item CAST_IRON_WOK;
	public static Item REFRIGERATOR;
	public static Item ELECTRIC_CHAINSAW;
	public static Item PRESSURE_COOKER;
	public static Item BONE_LADLE;
	public static Item ESPRESSO_MACHINE;
	public static Item WAFFLE_IRON;
	public static Item NOODLE_MAKER;
	public static Item FRY_BASKET;
	public static Item CHEF_CARVER;
	public static Item ROTISSERIE_SKEWER;
	public static Item BREAD_KNIFE;
	public static Item PURGATORY_CLEAVER;
	public static Item GLUTTONY_SILVERWARE;
	public static Item HOURGLASS_RUIN;
	public static Item BANQUET_HARVESTER;
	public static Item TWIN_CARVERS;
	public static Item REVOLVING_SCYTHE;
	public static Item ECLIPSE_CLEAVER;
	public static Item HEX_DOLL;

	public static final RegistryKey<ItemGroup> KITCHEN_GROUP =
			RegistryKey.of(RegistryKeys.ITEM_GROUP, Identifier.of(MOD_ID, "kitchen"));

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}

	/** 크리에이티브 탭에 보여 주는 순서의 무기 목록 */
	static List<Item> weapons() {
		return List.of(FRYING_PAN, ROLLING_PIN, CULINARY_TORCH, HAND_MIXER, KITCHEN_TONGS, RUBBER_GLOVES,
				CHINESE_CLEAVER, INDUCTION, SAUCE_BOTTLES, MEAT_TENDERIZER, TOASTER_LAUNCHER, KITCHEN_SHEARS,
				MICROWAVE_CANNON, CHEESE_GRATER, MEAT_HOOK,
				PIZZA_CUTTER, KNIFE_BLOCK,
				WOK_BURNER, PIZZA_WHEEL, CAST_IRON_WOK, REFRIGERATOR,
				ELECTRIC_CHAINSAW, PRESSURE_COOKER, BONE_LADLE, ESPRESSO_MACHINE, WAFFLE_IRON, NOODLE_MAKER, FRY_BASKET, CHEF_CARVER, ROTISSERIE_SKEWER, BREAD_KNIFE);
	}

	/** 전설 무기: 크리에이티브 탭에서 일반 무기 바로 아래의 따로 된 구역에 보인다. */
	static List<Item> legendaryWeapons() {
		return List.of(HEX_DOLL, PURGATORY_CLEAVER, GLUTTONY_SILVERWARE, HOURGLASS_RUIN, BANQUET_HARVESTER, TWIN_CARVERS, REVOLVING_SCYTHE, ECLIPSE_CLEAVER);
	}

	/** 일반 무기와 전설 무기 모두 */
	static List<Item> allWeapons() {
		return java.util.stream.Stream.concat(weapons().stream(), legendaryWeapons().stream()).toList();
	}

	@Override
	public void onInitialize() {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id("frying_pan"));
		// maxDamage 를 지정하지 않으므로 내구도가 없고, 절대 부서지지 않는다.
		Item.Settings settings = new Item.Settings()
				.registryKey(key)
				.maxCount(1)
				.enchantable(PanConfig.ENCHANTABILITY)
				.attributeModifiers(attributes());
		FRYING_PAN = Registry.register(Registries.ITEM, key, new FryingPanItem(settings));

		RegistryKey<Item> pinKey = RegistryKey.of(RegistryKeys.ITEM, id("rolling_pin"));
		ROLLING_PIN = Registry.register(Registries.ITEM, pinKey,
				new RollingPinItem(new Item.Settings().registryKey(pinKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> torchKey = RegistryKey.of(RegistryKeys.ITEM, id("culinary_torch"));
		CULINARY_TORCH = Registry.register(Registries.ITEM, torchKey,
				new CulinaryTorchItem(new Item.Settings().registryKey(torchKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)
						.attributeModifiers(weaponAttributes(TorchConfig.ATTACK_DAMAGE, TorchConfig.ATTACK_SPEED))));

		RegistryKey<Item> mixerKey = RegistryKey.of(RegistryKeys.ITEM, id("hand_mixer"));
		HAND_MIXER = Registry.register(Registries.ITEM, mixerKey,
				new HandMixerItem(new Item.Settings().registryKey(mixerKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)
						.attributeModifiers(weaponAttributes(MixerConfig.ATTACK_DAMAGE, MixerConfig.ATTACK_SPEED))));

		RegistryKey<Item> tongsKey = RegistryKey.of(RegistryKeys.ITEM, id("kitchen_tongs"));
		KITCHEN_TONGS = Registry.register(Registries.ITEM, tongsKey,
				new KitchenTongsItem(new Item.Settings().registryKey(tongsKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)
						.attributeModifiers(weaponAttributes(TongsConfig.ATTACK_DAMAGE, TongsConfig.ATTACK_SPEED))));

		RegistryKey<Item> glovesKey = RegistryKey.of(RegistryKeys.ITEM, id("rubber_gloves"));
		RUBBER_GLOVES = Registry.register(Registries.ITEM, glovesKey,
				new RubberGlovesItem(new Item.Settings().registryKey(glovesKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)
						.attributeModifiers(weaponAttributes(GloveConfig.ATTACK_DAMAGE, GloveConfig.ATTACK_SPEED))));

		RegistryKey<Item> cleaverKey = RegistryKey.of(RegistryKeys.ITEM, id("chinese_cleaver"));
		CHINESE_CLEAVER = Registry.register(Registries.ITEM, cleaverKey,
				new ChineseCleaverItem(new Item.Settings().registryKey(cleaverKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)
						.attributeModifiers(weaponAttributes(CleaverConfig.ATTACK_DAMAGE, CleaverConfig.ATTACK_SPEED))));

		RegistryKey<Item> inductionKey = RegistryKey.of(RegistryKeys.ITEM, id("induction"));
		INDUCTION = Registry.register(Registries.ITEM, inductionKey,
				new InductionItem(new Item.Settings().registryKey(inductionKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)
						.attributeModifiers(weaponAttributes(InductionConfig.ATTACK_DAMAGE, InductionConfig.ATTACK_SPEED))));

		RegistryKey<Item> sauceKey = RegistryKey.of(RegistryKeys.ITEM, id("sauce_bottles"));
		SAUCE_BOTTLES = Registry.register(Registries.ITEM, sauceKey,
				new SauceBottlesItem(new Item.Settings().registryKey(sauceKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> hammerKey = RegistryKey.of(RegistryKeys.ITEM, id("meat_tenderizer"));
		MEAT_TENDERIZER = Registry.register(Registries.ITEM, hammerKey,
				new MeatTenderizerItem(new Item.Settings().registryKey(hammerKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)
						.attributeModifiers(weaponAttributes(HammerConfig.ATTACK_DAMAGE, HammerConfig.ATTACK_SPEED))));

		RegistryKey<Item> toasterKey = RegistryKey.of(RegistryKeys.ITEM, id("toaster_launcher"));
		TOASTER_LAUNCHER = Registry.register(Registries.ITEM, toasterKey,
				new ToasterItem(new Item.Settings().registryKey(toasterKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> shearsKey = RegistryKey.of(RegistryKeys.ITEM, id("kitchen_shears"));
		KITCHEN_SHEARS = Registry.register(Registries.ITEM, shearsKey,
				new ShearsItem(new Item.Settings().registryKey(shearsKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> microwaveKey = RegistryKey.of(RegistryKeys.ITEM, id("microwave_cannon"));
		MICROWAVE_CANNON = Registry.register(Registries.ITEM, microwaveKey,
				new MicrowaveItem(new Item.Settings().registryKey(microwaveKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> graterKey = RegistryKey.of(RegistryKeys.ITEM, id("cheese_grater"));
		CHEESE_GRATER = Registry.register(Registries.ITEM, graterKey,
				new GraterItem(new Item.Settings().registryKey(graterKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> hookKey = RegistryKey.of(RegistryKeys.ITEM, id("meat_hook"));
		MEAT_HOOK = Registry.register(Registries.ITEM, hookKey,
				new MeatHookItem(new Item.Settings().registryKey(hookKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> pizzaKey = RegistryKey.of(RegistryKeys.ITEM, id("pizza_cutter"));
		PIZZA_CUTTER = Registry.register(Registries.ITEM, pizzaKey,
				new PizzaCutterItem(new Item.Settings().registryKey(pizzaKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> knifeKey = RegistryKey.of(RegistryKeys.ITEM, id("knife_block"));
		KNIFE_BLOCK = Registry.register(Registries.ITEM, knifeKey,
				new KnifeBlockItem(new Item.Settings().registryKey(knifeKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> wokKey = RegistryKey.of(RegistryKeys.ITEM, id("wok_burner"));
		WOK_BURNER = Registry.register(Registries.ITEM, wokKey,
				new WokBurnerItem(new Item.Settings().registryKey(wokKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> wheelKey = RegistryKey.of(RegistryKeys.ITEM, id("pizza_wheel"));
		PIZZA_WHEEL = Registry.register(Registries.ITEM, wheelKey,
				new PizzaWheelItem(new Item.Settings().registryKey(wheelKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> ironWokKey = RegistryKey.of(RegistryKeys.ITEM, id("cast_iron_wok"));
		CAST_IRON_WOK = Registry.register(Registries.ITEM, ironWokKey,
				new IronWokItem(new Item.Settings().registryKey(ironWokKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> fridgeKey = RegistryKey.of(RegistryKeys.ITEM, id("refrigerator"));
		REFRIGERATOR = Registry.register(Registries.ITEM, fridgeKey,
				new FridgeItem(new Item.Settings().registryKey(fridgeKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> chainsawKey = RegistryKey.of(RegistryKeys.ITEM, id("electric_chainsaw"));
		ELECTRIC_CHAINSAW = Registry.register(Registries.ITEM, chainsawKey,
				new ElectricChainsawItem(new Item.Settings().registryKey(chainsawKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> pressureKey = RegistryKey.of(RegistryKeys.ITEM, id("pressure_cooker"));
		PRESSURE_COOKER = Registry.register(Registries.ITEM, pressureKey,
				new PressureCookerItem(new Item.Settings().registryKey(pressureKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> ladleKey = RegistryKey.of(RegistryKeys.ITEM, id("bone_ladle"));
		BONE_LADLE = Registry.register(Registries.ITEM, ladleKey,
				new BoneLadleItem(new Item.Settings().registryKey(ladleKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> espressoKey = RegistryKey.of(RegistryKeys.ITEM, id("espresso_machine"));
		ESPRESSO_MACHINE = Registry.register(Registries.ITEM, espressoKey,
				new EspressoMachineItem(new Item.Settings().registryKey(espressoKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> waffleKey = RegistryKey.of(RegistryKeys.ITEM, id("waffle_iron"));
		WAFFLE_IRON = Registry.register(Registries.ITEM, waffleKey,
				new WaffleIronItem(new Item.Settings().registryKey(waffleKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> noodleKey = RegistryKey.of(RegistryKeys.ITEM, id("noodle_maker"));
		NOODLE_MAKER = Registry.register(Registries.ITEM, noodleKey,
				new NoodleMakerItem(new Item.Settings().registryKey(noodleKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> basketKey = RegistryKey.of(RegistryKeys.ITEM, id("fry_basket"));
		FRY_BASKET = Registry.register(Registries.ITEM, basketKey,
				new FryBasketItem(new Item.Settings().registryKey(basketKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> carverKey = RegistryKey.of(RegistryKeys.ITEM, id("chef_carver"));
		CHEF_CARVER = Registry.register(Registries.ITEM, carverKey,
				new CarverItem(new Item.Settings().registryKey(carverKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> skewerKey = RegistryKey.of(RegistryKeys.ITEM, id("rotisserie_skewer"));
		ROTISSERIE_SKEWER = Registry.register(Registries.ITEM, skewerKey,
				new SkewerItem(new Item.Settings().registryKey(skewerKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> breadKey = RegistryKey.of(RegistryKeys.ITEM, id("bread_knife"));
		BREAD_KNIFE = Registry.register(Registries.ITEM, breadKey,
				new BreadItem(new Item.Settings().registryKey(breadKey).maxCount(1)
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> hexKey = RegistryKey.of(RegistryKeys.ITEM, id("hex_doll"));
		HEX_DOLL = Registry.register(Registries.ITEM, hexKey,
				new HexDollItem(new Item.Settings().registryKey(hexKey).maxCount(1)
						.rarity(net.minecraft.util.Rarity.EPIC).fireproof()
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> purgatoryKey = RegistryKey.of(RegistryKeys.ITEM, id("purgatory_cleaver"));
		PURGATORY_CLEAVER = Registry.register(Registries.ITEM, purgatoryKey,
				new PurgatoryCleaverItem(new Item.Settings().registryKey(purgatoryKey).maxCount(1)
						.rarity(net.minecraft.util.Rarity.EPIC).fireproof()
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> gluttonyKey = RegistryKey.of(RegistryKeys.ITEM, id("gluttony_silverware"));
		GLUTTONY_SILVERWARE = Registry.register(Registries.ITEM, gluttonyKey,
				new SilverwareItem(new Item.Settings().registryKey(gluttonyKey).maxCount(1)
						.rarity(net.minecraft.util.Rarity.EPIC).fireproof()
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> hourglassKey = RegistryKey.of(RegistryKeys.ITEM, id("hourglass_ruin"));
		HOURGLASS_RUIN = Registry.register(Registries.ITEM, hourglassKey,
				new HourglassItem(new Item.Settings().registryKey(hourglassKey).maxCount(1)
						.rarity(net.minecraft.util.Rarity.EPIC).fireproof()
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> harvesterKey = RegistryKey.of(RegistryKeys.ITEM, id("banquet_harvester"));
		BANQUET_HARVESTER = Registry.register(Registries.ITEM, harvesterKey,
				new HarvestItem(new Item.Settings().registryKey(harvesterKey).maxCount(1)
						.rarity(net.minecraft.util.Rarity.EPIC).fireproof()
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> twinKey = RegistryKey.of(RegistryKeys.ITEM, id("twin_carvers"));
		TWIN_CARVERS = Registry.register(Registries.ITEM, twinKey,
				new TwinItem(new Item.Settings().registryKey(twinKey).maxCount(1)
						.rarity(net.minecraft.util.Rarity.EPIC).fireproof()
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> revolveKey = RegistryKey.of(RegistryKeys.ITEM, id("revolving_scythe"));
		REVOLVING_SCYTHE = Registry.register(Registries.ITEM, revolveKey,
				new RevolveItem(new Item.Settings().registryKey(revolveKey).maxCount(1)
						.rarity(net.minecraft.util.Rarity.EPIC).fireproof()
						.enchantable(PanConfig.ENCHANTABILITY)));

		RegistryKey<Item> eclipseKey = RegistryKey.of(RegistryKeys.ITEM, id("eclipse_cleaver"));
		ECLIPSE_CLEAVER = Registry.register(Registries.ITEM, eclipseKey,
				new EclipseItem(new Item.Settings().registryKey(eclipseKey).maxCount(1)
						.rarity(net.minecraft.util.Rarity.EPIC).fireproof()
						.enchantable(PanConfig.ENCHANTABILITY)));

		KitchenMaterials.register();
		KitchenFoods.register();
		KitchenDrops.register();
		KitchenBoss.register();
		KitchenRewards.register();
		FoodMonsters.register();
		Orders.register();
		Raids.register();

		// 전용 크리에이티브 탭: 무기, 방어구, 광석·재료, 식재료, 요리, 습격·의뢰 순서. 화면에서는 구역마다 배너가 붙는다.
		Registry.register(Registries.ITEM_GROUP, KITCHEN_GROUP, FabricItemGroup.builder()
				.displayName(Text.translatable("itemGroup.fryingpan.kitchen"))
				.icon(() -> new ItemStack(FRYING_PAN))
				.entries((displayContext, entries) -> {
					for (KitchenTabLayout.Section section : KitchenTabLayout.Section.values()) {
						KitchenTabLayout.items(section).forEach(entries::add);
					}
				})
				.build());

		EnchantTab.register(allWeapons());

		TongsSkills.register(); // 잡힌 대상의 행동을 막으므로 가장 먼저
		Stuns.register();
		AttackPace.register();
		HitFeel.register();
		PayloadTypeRegistry.playS2C().register(HitFeelPayload.ID, HitFeelPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(InductionAnimPayload.ID, InductionAnimPayload.CODEC);
		InductionSkills.register();
		PayloadTypeRegistry.playS2C().register(SauceAnimPayload.ID, SauceAnimPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(KetchupPayload.ID, KetchupPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(KetchupPayload.ID,
				(payload, context) -> SauceSkills.ketchup(context.player()));
		SauceSkills.register();
		PayloadTypeRegistry.playS2C().register(ToastAnimPayload.ID, ToastAnimPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ToastShotPayload.ID, ToastShotPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ToastShotPayload.ID,
				(payload, context) -> ToastSkills.shoot(context.player()));
		ToastSkills.register();
		PayloadTypeRegistry.playS2C().register(ShearAnimPayload.ID, ShearAnimPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ShearSnipPayload.ID, ShearSnipPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ShearSnipPayload.ID,
				(payload, context) -> ShearSkills.snip(context.player()));
		ShearProps.register();
		ShearSkills.register();
		ShearFinale.register();
		PayloadTypeRegistry.playS2C().register(MicrowaveAnimPayload.ID, MicrowaveAnimPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(MicrowaveShotPayload.ID, MicrowaveShotPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(MicrowaveShotPayload.ID,
				(payload, context) -> MicrowaveSkills.pulse(context.player()));
		Overheat.register();
		MicrowaveSkills.register();
		MicrowaveFinale.register();
		PayloadTypeRegistry.playS2C().register(GraterAnimPayload.ID, GraterAnimPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(GraterSwingPayload.ID, GraterSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(GraterSwingPayload.ID,
				(payload, context) -> GraterSkills.attack(context.player()));
		GraterSkills.register();
		GraterBlizzard.register();
		PayloadTypeRegistry.playS2C().register(MeatHookAnimPayload.ID, MeatHookAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(MeatHookChainPayload.ID, MeatHookChainPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(MeatHookReelPayload.ID, MeatHookReelPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(MeatHookSwingPayload.ID, MeatHookSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(MeatHookSwingPayload.ID,
				(payload, context) -> MeatHookSkills.attack(context.player()));
		MeatHookSkills.register();
		MeatHookFinale.register();
		PayloadTypeRegistry.playS2C().register(PizzaAnimPayload.ID, PizzaAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PizzaTorquePayload.ID, PizzaTorquePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PizzaDashPayload.ID, PizzaDashPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PizzaSwingPayload.ID, PizzaSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PizzaSwingPayload.ID,
				(payload, context) -> PizzaSkills.attack(context.player()));
		PizzaSkills.register();
		PizzaBoomerang.register();
		PayloadTypeRegistry.playS2C().register(KnifeAnimPayload.ID, KnifeAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(KnifeStatePayload.ID, KnifeStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(KnifeThrowPayload.ID, KnifeThrowPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(KnifeThrowPayload.ID,
				(payload, context) -> KnifeSkills.attack(context.player()));
		KnifeSkills.register();
		KnifeRain.register();
		PayloadTypeRegistry.playS2C().register(WokAnimPayload.ID, WokAnimPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(WokSwingPayload.ID, WokSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(WokSwingPayload.ID,
				(payload, context) -> WokSkills.smash(context.player()));
		WokSkills.register();
		WokHeat.register();
		WokStorm.register();
		PayloadTypeRegistry.playS2C().register(WheelAnimPayload.ID, WheelAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(WheelStatePayload.ID, WheelStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(WheelDashPayload.ID, WheelDashPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(WheelSwingPayload.ID, WheelSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(WheelSwingPayload.ID,
				(payload, context) -> WheelSkills.attack(context.player()));
		WheelSkills.register();
		WheelShredder.register();
		PayloadTypeRegistry.playS2C().register(IronWokAnimPayload.ID, IronWokAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(IronWokStatePayload.ID, IronWokStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(IronWokSwingPayload.ID, IronWokSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(IronWokSwingPayload.ID,
				(payload, context) -> IronWokSkills.attack(context.player()));
		IronWokSkills.register();
		IronWokBlast.register();
		PayloadTypeRegistry.playS2C().register(FridgeAnimPayload.ID, FridgeAnimPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(FridgeSwingPayload.ID, FridgeSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(FridgeSwingPayload.ID,
				(payload, context) -> FridgeSkills.attack(context.player()));
		FridgeChill.register();
		FridgeSkills.register();
		ColdSnap.register();
		PayloadTypeRegistry.playS2C().register(HexDollAnimPayload.ID, HexDollAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(HexStatePayload.ID, HexStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(HexSwingPayload.ID, HexSwingPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(HexSkillPayload.ID, HexSkillPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(HexSwingPayload.ID,
				(payload, context) -> HexSkills.attack(context.player()));
		ServerPlayNetworking.registerGlobalReceiver(HexSkillPayload.ID,
				(payload, context) -> {
					// 전설 무기는 키 슬롯을 함께 쓴다. 지금 든 무기의 스킬만 나간다.
					if (context.player().getMainHandStack().isOf(PURGATORY_CLEAVER)) {
						PurgatorySkills.skill(context.player(), payload.skill());
					} else if (context.player().getMainHandStack().isOf(GLUTTONY_SILVERWARE)) {
						GluttonySkills.skill(context.player(), payload.skill());
					} else if (context.player().getMainHandStack().isOf(HOURGLASS_RUIN)) {
						HourglassSkills.skill(context.player(), payload.skill());
					} else if (context.player().getMainHandStack().isOf(BANQUET_HARVESTER)) {
						HarvestSkills.skill(context.player(), payload.skill());
					} else if (context.player().getMainHandStack().isOf(TWIN_CARVERS)) {
						TwinSkills.skill(context.player(), payload.skill());
					} else if (context.player().getMainHandStack().isOf(REVOLVING_SCYTHE)) {
						RevolveSkills.skill(context.player(), payload.skill());
					} else if (context.player().getMainHandStack().isOf(ECLIPSE_CLEAVER)) {
						EclipseSkills.skill(context.player(), payload.skill());
					} else {
						HexSkills.skill(context.player(), payload.skill());
					}
				});
		PayloadTypeRegistry.playS2C().register(ChainsawAnimPayload.ID, ChainsawAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ChainsawStatePayload.ID, ChainsawStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ChainsawDashPayload.ID, ChainsawDashPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ChainsawSwingPayload.ID, ChainsawSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChainsawSwingPayload.ID,
				(payload, context) -> ChainsawSkills.attack(context.player()));
		ChainsawSkills.register();
		ChainsawReaper.register();
		PayloadTypeRegistry.playS2C().register(PressureAnimPayload.ID, PressureAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PressureStatePayload.ID, PressureStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PressureSwingPayload.ID, PressureSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PressureSwingPayload.ID,
				(payload, context) -> PressureSkills.attack(context.player()));
		PressureSkills.register();
		PressureOverdrive.register();
		PayloadTypeRegistry.playS2C().register(LadleAnimPayload.ID, LadleAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(LadleStatePayload.ID, LadleStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(LadleSwingPayload.ID, LadleSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(LadleSwingPayload.ID,
				(payload, context) -> LadleSkills.attack(context.player()));
		LadleSkills.register();
		LadleGeyser.register();
		Attachments.register();
		PayloadTypeRegistry.playC2S().register(AttachActionPayload.ID, AttachActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(AttachActionPayload.ID,
				(payload, context) -> Attachments.handleAction(context.player(), payload.slot()));
		PayloadTypeRegistry.playS2C().register(WaffleAnimPayload.ID, WaffleAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(WaffleStatePayload.ID, WaffleStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(WaffleSwingPayload.ID, WaffleSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(WaffleSwingPayload.ID,
				(payload, context) -> WaffleSkills.attack(context.player()));
		WaffleSkills.register();
		WafflePress.register();
		LegendFx.register();
		Phantoms.register();
		PayloadTypeRegistry.playS2C().register(NoodleAnimPayload.ID, NoodleAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(NoodleStatePayload.ID, NoodleStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(NoodleSwingPayload.ID, NoodleSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(NoodleSwingPayload.ID,
				(payload, context) -> NoodleSkills.attack(context.player()));
		NoodleSkills.register();
		NoodleFeast.register();
		PayloadTypeRegistry.playS2C().register(BasketAnimPayload.ID, BasketAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(BasketStatePayload.ID, BasketStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(BasketSwingPayload.ID, BasketSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(BasketSwingPayload.ID,
				(payload, context) -> BasketSkills.attack(context.player()));
		BasketSkills.register();
		BasketHaul.register();
		PayloadTypeRegistry.playS2C().register(CarverAnimPayload.ID, CarverAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(CarverStatePayload.ID, CarverStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(CarverSwingPayload.ID, CarverSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(CarverSwingPayload.ID,
				(payload, context) -> CarverSkills.attack(context.player()));
		CarverSkills.register();
		CarverFlurry.register();
		PayloadTypeRegistry.playS2C().register(SkewerAnimPayload.ID, SkewerAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SkewerStatePayload.ID, SkewerStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SkewerSwingPayload.ID, SkewerSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SkewerSwingPayload.ID,
				(payload, context) -> SkewerSkills.attack(context.player()));
		SkewerSkills.register();
		SkewerInferno.register();
		PayloadTypeRegistry.playS2C().register(BreadAnimPayload.ID, BreadAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(BreadStatePayload.ID, BreadStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(BreadSwingPayload.ID, BreadSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(BreadSwingPayload.ID,
				(payload, context) -> BreadSkills.attack(context.player()));
		BreadSkills.register();
		BreadSlice.register();
		PayloadTypeRegistry.playS2C().register(PurgatoryAnimPayload.ID, PurgatoryAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PurgatoryStatePayload.ID, PurgatoryStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PurgatorySwingPayload.ID, PurgatorySwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PurgatorySwingPayload.ID,
				(payload, context) -> PurgatorySkills.attack(context.player()));
		PurgatorySkills.register();
		PurgatoryJudgment.register();
		PayloadTypeRegistry.playS2C().register(GluttonyAnimPayload.ID, GluttonyAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GluttonyStatePayload.ID, GluttonyStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(GluttonySwingPayload.ID, GluttonySwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(GluttonySwingPayload.ID,
				(payload, context) -> GluttonySkills.attack(context.player()));
		GluttonySkills.register();
		GluttonyFeast.register();
		PayloadTypeRegistry.playS2C().register(HourglassAnimPayload.ID, HourglassAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(HourglassStatePayload.ID, HourglassStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(HourglassSwingPayload.ID, HourglassSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(HourglassSwingPayload.ID,
				(payload, context) -> HourglassSkills.attack(context.player()));
		HourglassSkills.register();
		HourglassFinale.register();
		PayloadTypeRegistry.playS2C().register(HarvestAnimPayload.ID, HarvestAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(HarvestStatePayload.ID, HarvestStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(HarvestSwingPayload.ID, HarvestSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(HarvestSwingPayload.ID,
				(payload, context) -> HarvestSkills.attack(context.player()));
		HarvestSkills.register();
		HarvestFinale.register();
		PayloadTypeRegistry.playS2C().register(TwinAnimPayload.ID, TwinAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(TwinStatePayload.ID, TwinStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(TwinSwingPayload.ID, TwinSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TwinSwingPayload.ID,
				(payload, context) -> TwinSkills.attack(context.player()));
		TwinSkills.register();
		TwinFinale.register();
		PayloadTypeRegistry.playS2C().register(RevolveAnimPayload.ID, RevolveAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(RevolveStatePayload.ID, RevolveStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(RevolveSwingPayload.ID, RevolveSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(RevolveSwingPayload.ID,
				(payload, context) -> RevolveSkills.attack(context.player()));
		RevolveSkills.register();
		RevolveFinale.register();
		PayloadTypeRegistry.playS2C().register(EclipseAnimPayload.ID, EclipseAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(EclipseStatePayload.ID, EclipseStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(EclipseSkyPayload.ID, EclipseSkyPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(EclipseSwingPayload.ID, EclipseSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(EclipseSwingPayload.ID,
				(payload, context) -> EclipseSkills.attack(context.player()));
		EclipseSkills.register();
		EclipseFinale.register();
		PayloadTypeRegistry.playS2C().register(EspressoAnimPayload.ID, EspressoAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(EspressoStatePayload.ID, EspressoStatePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(EspressoSwingPayload.ID, EspressoSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(EspressoSwingPayload.ID,
				(payload, context) -> EspressoSkills.attack(context.player()));
		EspressoSkills.register();
		EspressoOverdose.register();
		HexCurse.register();
		HexSkills.register();
		HexFinisher.register();
		HexRitual.register();
		PayloadTypeRegistry.playS2C().register(HammerAnimPayload.ID, HammerAnimPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(HammerSwingPayload.ID, HammerSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(HammerSwingPayload.ID, (payload, context) -> {
			if (!TongsSkills.isHeld(context.player())) {
				HammerSkills.swing(context.player(), payload.step());
			}
		});
		Tenderize.register();
		HammerSkills.register();
		PayloadTypeRegistry.playS2C().register(GrabStatePayload.ID, GrabStatePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(TongsAnimPayload.ID, TongsAnimPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(GrabInputPayload.ID, GrabInputPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(GrabInputPayload.ID, (payload, context) -> {
			if (Stuns.isStunned(context.player())) {
				return;
			}
			if (payload.action() == GrabInputPayload.SLAM) {
				TongsSkills.slam(context.player());
			} else if (payload.action() == GrabInputPayload.STRUGGLE) {
				TongsSkills.struggle(context.player());
			}
		});

		PayloadTypeRegistry.playC2S().register(SpecialAttackPayload.ID, SpecialAttackPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SpecialAttackPayload.ID,
				(payload, context) -> {
					if (TongsSkills.isHeld(context.player()) || Stuns.isStunned(context.player())) {
						return; // 집게에 잡혔거나 기절하면 아무것도 못 한다.
					}
					// F 키 하나로 들고 있는 무기의 특수공격이 나간다.
					SpecialAttack.tryStart(context.player());
					PinPress.tryStart(context.player());
					TorchBomb.tryStart(context.player());
					MixerSkills.tryTurbo(context.player());
					TongsSkills.tryGrab(context.player());
					GloveRush.tryStart(context.player());
					CleaverStorm.tryStart(context.player());
					InductionSkills.tryOverdrive(context.player());
					SauceSkills.tryFlood(context.player());
					HammerSkills.tryRush(context.player());
					ToastSkills.tryRain(context.player());
					ShearFinale.tryStart(context.player());
					MicrowaveFinale.tryStart(context.player());
					GraterBlizzard.tryStart(context.player());
					MeatHookFinale.tryStart(context.player());
					PizzaBoomerang.tryStart(context.player());
					KnifeRain.tryStart(context.player());
					WokStorm.tryStart(context.player());
					WheelShredder.tryStart(context.player());
					IronWokBlast.tryStart(context.player());
					ColdSnap.tryStart(context.player());
					ChainsawReaper.tryStart(context.player());
					PressureOverdrive.tryStart(context.player());
					LadleGeyser.tryStart(context.player());
					WafflePress.tryStart(context.player());
					NoodleFeast.tryStart(context.player());
					BasketHaul.tryStart(context.player());
					CarverFlurry.tryStart(context.player());
					SkewerInferno.tryStart(context.player());
					BreadSlice.tryStart(context.player());
					PurgatoryJudgment.tryStart(context.player());
					GluttonyFeast.tryStart(context.player());
					HourglassFinale.tryStart(context.player());
					HarvestFinale.tryStart(context.player());
					TwinFinale.tryStart(context.player());
					RevolveFinale.tryStart(context.player());
					EclipseFinale.tryStart(context.player());
					EspressoOverdose.tryStart(context.player());
					HexFinisher.tryStart(context.player());
				});
		PayloadTypeRegistry.playC2S().register(RollPayload.ID, RollPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(RollPayload.ID,
				(payload, context) -> {
					if (!TongsSkills.isHeld(context.player()) && !Stuns.isStunned(context.player())) {
						GiantRoll.tryStart(context.player());
					}
				});

		PayloadTypeRegistry.playS2C().register(GloveAnimPayload.ID, GloveAnimPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(GlovePunchPayload.ID, GlovePunchPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(GlovePunchPayload.ID, (payload, context) -> {
			if (!TongsSkills.isHeld(context.player()) && !Stuns.isStunned(context.player())) {
				GloveCombo.punch(context.player(), payload.step());
			}
		});

		PayloadTypeRegistry.playS2C().register(CleaverAnimPayload.ID, CleaverAnimPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(CleaverSwingPayload.ID, CleaverSwingPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(CleaverSwingPayload.ID, (payload, context) -> {
			if (!TongsSkills.isHeld(context.player()) && !Stuns.isStunned(context.player())) {
				CleaverSkills.swing(context.player(), payload.step());
			}
		});

		PayloadTypeRegistry.playS2C().register(SpinPayload.ID, SpinPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(KitchenMotionPayload.ID, KitchenMotionPayload.CODEC);
		AttackEntityCallback.EVENT.register(WideSwing::onAttack);
		// 밀대와 주방 가위는 직접 때리지 않고, 전용 공격만 피해를 준다.
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
				player.getMainHandStack().isOf(ROLLING_PIN) || player.getMainHandStack().isOf(KITCHEN_SHEARS)
						? ActionResult.FAIL : ActionResult.PASS);
		ShieldBlock.register();
		GiantPins.register();
		GiantRoll.register();
		PinPress.register();
		PinSpin.register();
		TorchBomb.register();
		MixerSkills.register();
		GloveCombo.register();
		GloveGuard.register();
		GloveRush.register();
		CleaverSkills.register();
		CleaverBleed.register();
		CleaverStorm.register();
		// 토치로 때리면 먼저 불을 붙인다. (한 방에 잡아도 구운 고기가 나오게)
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
			if (!world.isClient && !player.isSpectator() && player.getMainHandStack().isOf(CULINARY_TORCH)
					&& entity instanceof LivingEntity target && !player.isTeammate(target)
					&& (!(target instanceof PlayerEntity other) || player.shouldDamagePlayer(other))) {
				target.setOnFireFor(TorchConfig.MELEE_BURN_SECONDS);
			}
			return ActionResult.PASS;
		});
		PayloadTypeRegistry.playS2C().register(SkillCooldownPayload.ID, SkillCooldownPayload.CODEC);
		SkillCooldowns.register();
		RecipeUnlock.register();
		SpecialAttack.register();
		Synergy.register();
		OffhandGuard.register();
	}

	private static AttributeModifiersComponent weaponAttributes(double damage, double speed) {
		return AttributeModifiersComponent.builder()
				.add(EntityAttributes.ATTACK_DAMAGE,
						new EntityAttributeModifier(Item.BASE_ATTACK_DAMAGE_MODIFIER_ID,
								damage - 1.0, EntityAttributeModifier.Operation.ADD_VALUE),
						AttributeModifierSlot.MAINHAND)
				.add(EntityAttributes.ATTACK_SPEED,
						new EntityAttributeModifier(Item.BASE_ATTACK_SPEED_MODIFIER_ID,
								speed - 4.0, EntityAttributeModifier.Operation.ADD_VALUE),
						AttributeModifierSlot.MAINHAND)
				.build();
	}

	private static AttributeModifiersComponent attributes() {
		return AttributeModifiersComponent.builder()
				.add(EntityAttributes.ATTACK_DAMAGE,
						new EntityAttributeModifier(Item.BASE_ATTACK_DAMAGE_MODIFIER_ID,
								PanConfig.ATTACK_DAMAGE - 1.0, EntityAttributeModifier.Operation.ADD_VALUE),
						AttributeModifierSlot.MAINHAND)
				.add(EntityAttributes.ATTACK_SPEED,
						new EntityAttributeModifier(Item.BASE_ATTACK_SPEED_MODIFIER_ID,
								PanConfig.ATTACK_SPEED - 4.0, EntityAttributeModifier.Operation.ADD_VALUE),
						AttributeModifierSlot.MAINHAND)
				.add(EntityAttributes.ENTITY_INTERACTION_RANGE,
						new EntityAttributeModifier(id("reach"),
								PanConfig.EXTRA_REACH, EntityAttributeModifier.Operation.ADD_VALUE),
						AttributeModifierSlot.MAINHAND)
				.build();
	}
}
