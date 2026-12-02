package kr.fryingpan;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import net.minecraft.component.type.ConsumableComponents;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.item.consume.ApplyEffectsConsumeEffect;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Formatting;

/** 모드의 식재료와 완성 요리 */
public final class KitchenFoods {
	/** 크리에이티브 탭에 보이는 순서 (재료, 완성 요리) */
	private static final List<Item> ALL = new ArrayList<>();

	public static Item RAW_PORK_CUTLET;
	public static Item CRISPY_TONKATSU;
	public static Item TRIMMED_PRIME_BEEF;
	public static Item JUICY_CUBE_STEAK;
	public static Item PREPPED_CHICKEN_DRUMSTICK;
	public static Item GOLDEN_CRISPY_CHICKEN;
	public static Item WHIPPED_MERINGUE_BATTER;
	public static Item SWEET_MERINGUE_COOKIE;
	public static Item MARINATED_RAW_SKEWER;
	public static Item CHARGRILLED_SAUCE_SKEWER;
	public static Item CRISPY_GOLDEN_TOAST;
	public static Item TOMATO;
	public static Item CHILI;
	public static Item ONION;
	public static Item BROCCOLI;
	public static Item SPICY_TOMATO_STEW;
	public static Item VEGGIE_MEDLEY;

	private KitchenFoods() {
	}

	static void register() {
		// 육망치: 허기 10, 30초 힘 I + 저항 I
		RAW_PORK_CUTLET = ingredient("raw_pork_cutlet", 3);
		CRISPY_TONKATSU = dish("crispy_tonkatsu", 10, 0.8F, 1.6F, "tooltip.fryingpan.hearty",
				effect(StatusEffects.STRENGTH, 30, 0), effect(StatusEffects.RESISTANCE, 30, 0));
		// 중식도: 허기 10, 35초 힘 I + 재생 I
		TRIMMED_PRIME_BEEF = ingredient("trimmed_prime_beef", 3);
		JUICY_CUBE_STEAK = dish("juicy_cube_steak", 10, 0.8F, 1.6F, "tooltip.fryingpan.cube_steak",
				effect(StatusEffects.STRENGTH, 35, 0), effect(StatusEffects.REGENERATION, 35, 0));
		// 프라이팬: 허기 8, 35초 신속 II + 점프 강화 I
		PREPPED_CHICKEN_DRUMSTICK = ingredient("prepped_chicken_drumstick", 2);
		GOLDEN_CRISPY_CHICKEN = dish("golden_crispy_chicken", 8, 0.6F, 1.6F, "tooltip.fryingpan.crispy_chicken",
				effect(StatusEffects.SPEED, 35, 1), effect(StatusEffects.JUMP_BOOST, 35, 0));
		// 핸드믹서: 허기 6, 두 배 빨리 먹고 30초 성급함 II + 느린 낙하
		WHIPPED_MERINGUE_BATTER = ingredient("whipped_meringue_batter", 2);
		SWEET_MERINGUE_COOKIE = dish("sweet_meringue_cookie", 6, 0.4F, 0.8F, "tooltip.fryingpan.meringue",
				effect(StatusEffects.HASTE, 30, 1), effect(StatusEffects.SLOW_FALLING, 30, 0));
		// 케첩 & 머스타드: 허기 8, 35초 화염 저항 + 야간 투시
		MARINATED_RAW_SKEWER = ingredient("marinated_raw_skewer", 3);
		CHARGRILLED_SAUCE_SKEWER = dish("chargrilled_sauce_skewer", 8, 0.6F, 1.6F, "tooltip.fryingpan.skewer",
				effect(StatusEffects.FIRE_RESISTANCE, 35, 0), effect(StatusEffects.NIGHT_VISION, 35, 0));
		// 토스터기: 허기 6, 20초 신속 I
		CRISPY_GOLDEN_TOAST = dish("crispy_golden_toast", 6, 0.6F, 1.6F, "tooltip.fryingpan.golden_toast",
				effect(StatusEffects.SPEED, 20, 0));
		// 식재료 몬스터에게서 얻는 채소와 그 요리
		TOMATO = ingredient("tomato", 2);
		CHILI = ingredient("chili", 1);
		ONION = ingredient("onion", 1);
		BROCCOLI = ingredient("broccoli", 2);
		SPICY_TOMATO_STEW = stew("spicy_tomato_stew", 10, "tooltip.fryingpan.tomato_stew",
				effect(StatusEffects.STRENGTH, 30, 0), effect(StatusEffects.FIRE_RESISTANCE, 30, 0));
		VEGGIE_MEDLEY = stew("veggie_medley", 8, "tooltip.fryingpan.veggie_medley",
				effect(StatusEffects.REGENERATION, 15, 0), effect(StatusEffects.RESISTANCE, 30, 0));
	}

	public static List<Item> all() {
		return List.copyOf(ALL);
	}

	/** 토치 불꽃으로 익힌 결과. 머랭 반죽처럼 불꽃으로 익히지 않는 것은 null */
	static Item torched(Item raw) {
		if (raw == RAW_PORK_CUTLET) {
			return CRISPY_TONKATSU;
		}
		if (raw == TRIMMED_PRIME_BEEF) {
			return JUICY_CUBE_STEAK;
		}
		if (raw == PREPPED_CHICKEN_DRUMSTICK) {
			return GOLDEN_CRISPY_CHICKEN;
		}
		return raw == MARINATED_RAW_SKEWER ? CHARGRILLED_SAUCE_SKEWER : null;
	}

	private static StatusEffectInstance effect(RegistryEntry<StatusEffect> type, int seconds, int amplifier) {
		return new StatusEffectInstance(type, seconds * 20, amplifier);
	}

	private static Item ingredient(String name, int nutrition) {
		return item(name, settings -> new KitchenFoodItem(settings.food(
				new FoodComponent.Builder().nutrition(nutrition).saturationModifier(0.3F).build()),
				"tooltip.fryingpan." + name, Formatting.GRAY));
	}

	/** 완성 요리: 배가 불러도 먹을 수 있다. */
	private static Item dish(String name, int nutrition, float saturation, float seconds, String tooltip,
			StatusEffectInstance... effects) {
		return item(name, settings -> new KitchenFoodItem(settings.food(
				new FoodComponent.Builder().nutrition(nutrition).saturationModifier(saturation).alwaysEdible().build(),
				ConsumableComponents.food().consumeSeconds(seconds)
						.consumeEffect(new ApplyEffectsConsumeEffect(List.of(effects))).build()), tooltip, Formatting.GOLD));
	}

	/** 그릇에 담긴 요리: 먹으면 그릇이 남고 하나씩만 쌓인다. */
	private static Item stew(String name, int nutrition, String tooltip, StatusEffectInstance... effects) {
		return item(name, settings -> new KitchenFoodItem(settings.maxCount(16).useRemainder(Items.BOWL).food(
				new FoodComponent.Builder().nutrition(nutrition).saturationModifier(0.8F).alwaysEdible().build(),
				ConsumableComponents.food().consumeEffect(new ApplyEffectsConsumeEffect(List.of(effects))).build()),
				tooltip, Formatting.GOLD));
	}

	private static Item item(String name, Function<Item.Settings, Item> factory) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, FryingPanMod.id(name));
		Item item = Registry.register(Registries.ITEM, key, factory.apply(new Item.Settings().registryKey(key)));
		ALL.add(item);
		return item;
	}
}
