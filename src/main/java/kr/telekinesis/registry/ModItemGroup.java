package kr.telekinesis.registry;

import kr.telekinesis.TelekinesisMod;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;

public final class ModItemGroup {
	public static final ItemGroup MAIN = FabricItemGroup.builder()
			.icon(() -> new ItemStack(ModItems.TELEKINETIC_BRACELET))
			.displayName(Text.translatable("itemGroup.telekinesis"))
			.entries((context, entries) -> {
				entries.add(ModItems.TELEKINETIC_BRACELET);
				entries.add(ModItems.DIAMOND_PSY_CORE);
				entries.add(ModItems.DIAMOND_TELEKINETIC_BRACELET);
				entries.add(ModItems.NETHERITE_PSY_CORE);
				entries.add(ModItems.NETHERITE_TELEKINETIC_BRACELET);
			})
			.build();

	private ModItemGroup() {
	}

	public static void register() {
		Registry.register(Registries.ITEM_GROUP, TelekinesisMod.id("main"), MAIN);
	}
}
