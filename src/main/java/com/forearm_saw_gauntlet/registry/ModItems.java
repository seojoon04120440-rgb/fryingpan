package com.forearm_saw_gauntlet.registry;

import com.forearm_saw_gauntlet.ForearmSawGauntletMod;
import com.forearm_saw_gauntlet.item.ForearmSawGauntletItem;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Rarity;

public final class ModItems {
	public static final Item GAUNTLET = Registry.register(
			Registries.ITEM,
			ForearmSawGauntletMod.id("forearm_saw_gauntlet"),
			new ForearmSawGauntletItem(new FabricItemSettings().maxCount(1).fireproof().rarity(Rarity.RARE)));

	private ModItems() {
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> entries.add(GAUNTLET));
	}
}
