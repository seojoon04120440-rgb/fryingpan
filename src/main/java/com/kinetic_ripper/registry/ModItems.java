package com.kinetic_ripper.registry;

import com.kinetic_ripper.KineticRipperMod;
import com.kinetic_ripper.item.KineticRipperItem;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Rarity;

public final class ModItems {
	public static final Item KINETIC_RIPPER = Registry.register(
			Registries.ITEM,
			KineticRipperMod.id("kinetic_ripper"),
			new KineticRipperItem(new FabricItemSettings().maxCount(1).fireproof().rarity(Rarity.RARE)));

	private ModItems() {
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> entries.add(KINETIC_RIPPER));
	}
}
