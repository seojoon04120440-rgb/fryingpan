package kr.fryingpan;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Formatting;

/** 습격과 의뢰에 쓰는 아이템: 미끼 바구니, 서빙 벨, 미식 코인 */
public final class KitchenRewards {
	private static final List<Item> ALL = new ArrayList<>();

	public static Item RAID_BASKET;
	public static Item SERVICE_BELL;
	public static Item COIN;

	private KitchenRewards() {
	}

	static void register() {
		RAID_BASKET = item("raid_basket", settings -> new RaidBasketItem(settings.maxCount(16)));
		SERVICE_BELL = item("service_bell", settings -> new ServiceBellItem(settings.maxCount(1)));
		COIN = item("gourmet_coin", settings -> new KitchenFoodItem(settings, "tooltip.fryingpan.gourmet_coin",
				Formatting.GOLD));
	}

	public static List<Item> all() {
		return List.copyOf(ALL);
	}

	private static Item item(String name, Function<Item.Settings, Item> factory) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, FryingPanMod.id(name));
		Item item = Registry.register(Registries.ITEM, key, factory.apply(new Item.Settings().registryKey(key)));
		ALL.add(item);
		return item;
	}
}
