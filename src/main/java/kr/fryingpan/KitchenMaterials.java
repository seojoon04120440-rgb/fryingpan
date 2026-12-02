package kr.fryingpan;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.ExperienceDroppingBlock;
import net.minecraft.block.MapColor;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.item.equipment.ArmorMaterial;
import net.minecraft.item.equipment.EquipmentAssetKeys;
import net.minecraft.item.equipment.EquipmentType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Rarity;
import net.minecraft.util.math.intprovider.UniformIntProvider;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.PlacedFeature;

/** 신규 광석, 제작 재료, 셰프 방어구 */
public final class KitchenMaterials {
	private static final List<Item> ALL = new ArrayList<>();
	private static final int SET_REFRESH = 20;

	public static Block CHROME_ORE;
	public static Block DEEPSLATE_CHROME_ORE;
	public static Block EMBERSTONE_ORE;

	public static Item RAW_CHROME;
	public static Item CHROME_INGOT;
	public static Item EMBER_CRYSTAL;
	public static Item KITCHEN_CORE;
	public static Item MAD_CHEF_CORE;
	public static Item SUSPICIOUS_RECIPE;
	public static Item CHEF_HAT;
	public static Item CHEF_JACKET;
	public static Item CHEF_PANTS;
	public static Item CHEF_BOOTS;
	public static Item MASTER_CHEF_HAT;
	public static Item WITCH_THREAD;
	public static Item CURSED_WHEAT;
	public static Item BLACK_IRON_TACK;
	public static Item CHARM_EGG;
	public static Item CHARM_SALT;
	public static Item CHARM_CHILI;
	public static Item CHARM_HERB;
	public static Item CHARM_GARLIC;

	public static final RegistryKey<PlacedFeature> CHROME_FEATURE =
			RegistryKey.of(RegistryKeys.PLACED_FEATURE, FryingPanMod.id("ore_chrome"));
	public static final RegistryKey<PlacedFeature> EMBER_FEATURE =
			RegistryKey.of(RegistryKeys.PLACED_FEATURE, FryingPanMod.id("ore_emberstone"));

	private KitchenMaterials() {
	}

	static void register() {
		CHROME_ORE = ore("chrome_ore", AbstractBlock.Settings.create().mapColor(MapColor.STONE_GRAY)
				.requiresTool().strength(3.0F, 3.0F));
		DEEPSLATE_CHROME_ORE = ore("deepslate_chrome_ore", AbstractBlock.Settings.create()
				.mapColor(MapColor.DEEPSLATE_GRAY).requiresTool().strength(4.5F, 3.0F).sounds(BlockSoundGroup.DEEPSLATE));
		EMBERSTONE_ORE = ore("emberstone_ore", AbstractBlock.Settings.create().mapColor(MapColor.DARK_RED)
				.requiresTool().strength(3.0F, 3.0F).sounds(BlockSoundGroup.NETHER_ORE).luminance(state -> 4));

		RAW_CHROME = material("raw_chrome", new Item.Settings());
		CHROME_INGOT = material("chrome_ingot", new Item.Settings());
		EMBER_CRYSTAL = material("ember_crystal", new Item.Settings().fireproof());
		KITCHEN_CORE = material("kitchen_core", new Item.Settings().rarity(Rarity.RARE).fireproof());
		MAD_CHEF_CORE = material("mad_chef_core", new Item.Settings().rarity(Rarity.EPIC).fireproof());
		SUSPICIOUS_RECIPE = item("suspicious_recipe", SummonItem::new,
				new Item.Settings().rarity(Rarity.UNCOMMON).maxCount(16));

		// 전설 무기(심연의 저주인형) 재료
		WITCH_THREAD = material("witch_thread", new Item.Settings().rarity(Rarity.UNCOMMON));
		CURSED_WHEAT = material("cursed_wheat", new Item.Settings().rarity(Rarity.RARE));
		BLACK_IRON_TACK = material("black_iron_tack", new Item.Settings().rarity(Rarity.UNCOMMON).fireproof());

		// 무기 부착물
		CHARM_EGG = material("charm_egg", new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON));
		CHARM_SALT = material("charm_salt", new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON));
		CHARM_CHILI = material("charm_chili", new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON));
		CHARM_HERB = material("charm_herb", new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON));
		CHARM_GARLIC = material("charm_garlic", new Item.Settings().maxCount(16).rarity(Rarity.UNCOMMON));

		ArmorMaterial chef = armorMaterial("chef", 3.0F);
		ArmorMaterial master = armorMaterial("master_chef", 3.5F);
		CHEF_HAT = armor("chef_hat", chef, EquipmentType.HELMET, new Item.Settings());
		CHEF_JACKET = armor("chef_jacket", chef, EquipmentType.CHESTPLATE, new Item.Settings());
		CHEF_PANTS = armor("chef_pants", chef, EquipmentType.LEGGINGS, new Item.Settings());
		CHEF_BOOTS = armor("chef_boots", chef, EquipmentType.BOOTS, new Item.Settings());
		MASTER_CHEF_HAT = armor("master_chef_hat", master, EquipmentType.HELMET,
				new Item.Settings().rarity(Rarity.EPIC).fireproof());

		BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(),
				GenerationStep.Feature.UNDERGROUND_ORES, CHROME_FEATURE);
		BiomeModifications.addFeature(BiomeSelectors.foundInTheNether(),
				GenerationStep.Feature.UNDERGROUND_DECORATION, EMBER_FEATURE);

		// 4부위 세트 효과: 화염 저항 (2초마다가 아니라 1초마다 확인)
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTicks() % SET_REFRESH != 0) {
				return;
			}
			for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
				if (fullSet(player)) {
					player.addStatusEffect(new StatusEffectInstance(
							StatusEffects.FIRE_RESISTANCE, SET_REFRESH * 3, 0, true, false, true));
				}
			}
		});
	}

	public static boolean fullSet(LivingEntity entity) {
		var head = entity.getEquippedStack(EquipmentSlot.HEAD);
		return (head.isOf(CHEF_HAT) || head.isOf(MASTER_CHEF_HAT))
				&& entity.getEquippedStack(EquipmentSlot.CHEST).isOf(CHEF_JACKET)
				&& entity.getEquippedStack(EquipmentSlot.LEGS).isOf(CHEF_PANTS)
				&& entity.getEquippedStack(EquipmentSlot.FEET).isOf(CHEF_BOOTS);
	}

	/** 크리에이티브 탭에 보이는 순서 */
	public static List<Item> all() {
		return List.copyOf(ALL);
	}

	private static ArmorMaterial armorMaterial(String name, float toughness) {
		return new ArmorMaterial(37, Map.of(
				EquipmentType.HELMET, name.equals("chef") ? 3 : 4,
				EquipmentType.CHESTPLATE, 8,
				EquipmentType.LEGGINGS, 6,
				EquipmentType.BOOTS, 3,
				EquipmentType.BODY, 11),
				18, SoundEvents.ITEM_ARMOR_EQUIP_IRON, toughness, 0.05F,
				TagKey.of(RegistryKeys.ITEM, FryingPanMod.id("repairs_chef_armor")),
				RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, FryingPanMod.id(name)));
	}

	private static Block ore(String name, AbstractBlock.Settings settings) {
		RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, FryingPanMod.id(name));
		Block block = Registry.register(Registries.BLOCK, key,
				new ExperienceDroppingBlock(UniformIntProvider.create(2, 5), settings.registryKey(key)));
		item(name, s -> new BlockItem(block, s) {
			@Override
			public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
				tooltip.add(Text.translatable("tooltip.fryingpan." + name).formatted(Formatting.GRAY));
			}
		}, new Item.Settings().useBlockPrefixedTranslationKey());
		return block;
	}

	private static Item material(String name, Item.Settings settings) {
		return item(name, s -> new KitchenFoodItem(s, "tooltip.fryingpan." + name,
				Formatting.GRAY), settings);
	}

	private static Item armor(String name, ArmorMaterial material, EquipmentType type, Item.Settings settings) {
		return item(name, s -> new ArmorItem(material, type, s) {
			@Override
			public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType kind) {
				tooltip.add(Text.translatable("tooltip.fryingpan.chef_set").formatted(Formatting.GOLD));
				if (stack.isOf(MASTER_CHEF_HAT)) {
					tooltip.add(Text.translatable("tooltip.fryingpan.master_set").formatted(Formatting.LIGHT_PURPLE));
				}
			}
		}, settings);
	}

	private static Item item(String name, Function<Item.Settings, Item> factory, Item.Settings settings) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, FryingPanMod.id(name));
		Item item = Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
		ALL.add(item);
		return item;
	}
}
