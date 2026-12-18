package com.ares_spear;

import com.ares_spear.item.MarkOfWarItem;
import com.ares_spear.item.SpearOfAresItem;
import com.ares_spear.item.UnbreakableMaterial;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ToolMaterials;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

public final class ModItems {
    public static final MarkOfWarItem MARK_OF_WAR = Registry.register(Registries.ITEM, AresSpearMod.id("mark_of_war"),
            new MarkOfWarItem(new Item.Settings().maxCount(16).fireproof().rarity(Rarity.EPIC)));

    /** NETHERITE tool material (4 + 6 + 1 = 11 attack damage, 1.4 attacks per second) with the durability removed. */
    public static final SpearOfAresItem SPEAR_OF_ARES = Registry.register(Registries.ITEM, AresSpearMod.id("spear_of_ares"),
            new SpearOfAresItem(new UnbreakableMaterial(ToolMaterials.NETHERITE), 6, -2.6f,
                    new Item.Settings().maxCount(1).fireproof().rarity(Rarity.EPIC)));

    public static final ItemGroup GROUP = Registry.register(Registries.ITEM_GROUP, AresSpearMod.id("main"),
            FabricItemGroup.builder()
                    .icon(() -> new ItemStack(SPEAR_OF_ARES))
                    .displayName(Text.translatable("itemGroup.ares_spear"))
                    .entries((ctx, entries) -> {
                        entries.add(MARK_OF_WAR);
                        entries.add(SPEAR_OF_ARES);
                    })
                    .build());

    private ModItems() {}

    public static void register() {
        // static init
    }
}
