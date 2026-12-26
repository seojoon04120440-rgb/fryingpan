package kr.hwando.registry;

import kr.hwando.HwandoArt;
import kr.hwando.item.HwandoItem;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Rarity;

public final class ModItems {
	public static final Item HWANDO = new HwandoItem(new Item.Settings().rarity(Rarity.RARE).fireproof());
	/** 빈 칼집. 환도를 만드는 재료이고, 환도를 들면 허리에 찬 모습으로도 보인다. */
	public static final Item HWANDO_SCABBARD = new Item(new Item.Settings().maxCount(1));

	private ModItems() {
	}

	public static void register() {
		Registry.register(Registries.ITEM, HwandoArt.id("hwando"), HWANDO);
		Registry.register(Registries.ITEM, HwandoArt.id("hwando_scabbard"), HWANDO_SCABBARD);
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
			entries.add(HWANDO);
			entries.add(HWANDO_SCABBARD);
		});
	}
}
