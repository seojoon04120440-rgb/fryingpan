package kr.fryingpan;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;

/**
 * 전용 인챈트 책만 모은 크리에이티브 탭. 한 줄(9칸)이 무기 하나다:
 * 맨 앞에 무기, 이어서 최고 레벨 책, 남는 칸에는 한 단계씩 낮은 책.
 */
public final class EnchantTab {
	public static final RegistryKey<ItemGroup> KEY =
			RegistryKey.of(RegistryKeys.ITEM_GROUP, FryingPanMod.id("enchants"));
	private static final int ROW = 9;

	private EnchantTab() {
	}

	static void register(List<Item> weapons) {
		Registry.register(Registries.ITEM_GROUP, KEY, FabricItemGroup.builder()
				.displayName(Text.translatable("itemGroup.fryingpan.enchants"))
				.icon(() -> new ItemStack(Items.ENCHANTED_BOOK))
				.entries((displayContext, entries) -> {
					List<RegistryEntry<Enchantment>> mine = new ArrayList<>();
					displayContext.lookup().getOrThrow(RegistryKeys.ENCHANTMENT).streamEntries()
							.filter(EnchantTab::isKitchen).forEach(mine::add);
					for (Item weapon : weapons) {
						for (ItemStack stack : row(weapon, mine)) {
							// 검색 탭에는 바닐라가 이미 넣으므로 이 탭에서만 보여 준다.
							entries.add(stack, ItemGroup.StackVisibility.PARENT_TAB_ONLY);
						}
					}
				})
				.build());
		// 재료 탭에 다른 인챈트와 섞여 흩어져 있던 책은 이 탭으로 옮긴다. (검색에는 그대로 나온다)
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS)
				.register(entries -> entries.getDisplayStacks().removeIf(EnchantTab::isKitchenBook));
	}

	/** 무기 하나의 줄. 전용 인챈트가 없으면 빈 목록 */
	private static List<ItemStack> row(Item weapon, List<RegistryEntry<Enchantment>> enchantments) {
		ItemStack icon = new ItemStack(weapon);
		List<RegistryEntry<Enchantment>> own = enchantments.stream()
				.filter(entry -> entry.value().isAcceptableItem(icon)).toList();
		List<ItemStack> row = new ArrayList<>();
		if (own.isEmpty()) {
			return row;
		}
		row.add(icon);
		for (int below = 0; row.size() < ROW; below++) {
			int before = row.size();
			for (RegistryEntry<Enchantment> entry : own) {
				int level = entry.value().getMaxLevel() - below;
				if (level >= 1 && row.size() < ROW) {
					ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
					book.addEnchantment(entry, level);
					row.add(book);
				}
			}
			if (row.size() == before) {
				break;
			}
		}
		return row;
	}

	private static boolean isKitchen(RegistryEntry<Enchantment> entry) {
		return entry.getKey().map(key -> key.getValue().getNamespace().equals(FryingPanMod.MOD_ID)).orElse(false);
	}

	/** 이 모드의 인챈트만 담긴 마법이 부여된 책 */
	public static boolean isKitchenBook(ItemStack stack) {
		ItemEnchantmentsComponent stored = stack.get(DataComponentTypes.STORED_ENCHANTMENTS);
		return stack.isOf(Items.ENCHANTED_BOOK) && stored != null && !stored.isEmpty()
				&& stored.getEnchantments().stream().allMatch(EnchantTab::isKitchen);
	}
}
