package kr.gravityvector.registry;

import kr.gravityvector.GravityVectorMod;
import kr.gravityvector.item.GravityBraceletItem;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Rarity;

public final class ModItems {
	public static final GravityBraceletItem GRAVITY_BRACELET =
			new GravityBraceletItem(new Item.Settings().maxCount(1).rarity(Rarity.EPIC));

	private ModItems() {
	}

	public static void register() {
		Registry.register(Registries.ITEM, GravityVectorMod.id("gravity_vector_bracelet"), GRAVITY_BRACELET);
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(e -> e.add(GRAVITY_BRACELET));
	}
}
