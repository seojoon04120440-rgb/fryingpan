package kr.fryingpan;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * 전용 크리에이티브 탭의 분류. 구역마다 한 줄을 비워 두고(화면에서는 그 줄에 배너를 그린다),
 * 아이템은 구역별로 새 줄에서 시작한다.
 */
public final class KitchenTabLayout {
	public static final int COLUMNS = 9;

	/** 위에서부터 보이는 순서 */
	public enum Section {
		WEAPONS, LEGENDARY, ATTACHMENTS, ARMOR, MATERIALS, INGREDIENTS, DISHES, PLAY;

		public String id() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}

		public String translationKey() {
			return "tab.fryingpan.section." + id();
		}
	}

	private KitchenTabLayout() {
	}

	public static List<Item> items(Section section) {
		return switch (section) {
			case WEAPONS -> FryingPanMod.weapons();
			case LEGENDARY -> FryingPanMod.legendaryWeapons();
			case ATTACHMENTS -> List.copyOf(KitchenMaterials.CHARMS.values());
			case ARMOR -> List.of(KitchenMaterials.CHEF_HAT, KitchenMaterials.CHEF_JACKET, KitchenMaterials.CHEF_PANTS,
					KitchenMaterials.CHEF_BOOTS, KitchenMaterials.MASTER_CHEF_HAT);
			case MATERIALS -> KitchenMaterials.all().stream()
					.filter(item -> item != KitchenMaterials.SUSPICIOUS_RECIPE && !items(Section.ARMOR).contains(item)
						&& !KitchenMaterials.CHARMS.containsValue(item))
					.toList();
			case INGREDIENTS -> List.of(KitchenFoods.RAW_PORK_CUTLET, KitchenFoods.TRIMMED_PRIME_BEEF,
					KitchenFoods.PREPPED_CHICKEN_DRUMSTICK, KitchenFoods.WHIPPED_MERINGUE_BATTER,
					KitchenFoods.MARINATED_RAW_SKEWER, KitchenFoods.TOMATO, KitchenFoods.CHILI, KitchenFoods.ONION,
					KitchenFoods.BROCCOLI);
			case DISHES -> KitchenFoods.all().stream().filter(item -> !items(Section.INGREDIENTS).contains(item))
					.toList();
			case PLAY -> {
				List<Item> play = new ArrayList<>(KitchenRewards.all());
				play.add(KitchenMaterials.SUSPICIOUS_RECIPE);
				yield List.copyOf(play);
			}
		};
	}

	/** 어느 구역에도 없는 아이템(다른 모드가 탭에 넣은 것)은 마지막 구역으로 본다. */
	public static Section sectionOf(Item item) {
		for (Section section : Section.values()) {
			if (items(section).contains(item)) {
				return section;
			}
		}
		return Section.PLAY;
	}

	/** 탭의 아이템을 화면 배치로 바꾼다. 빈 칸은 {@link ItemStack#EMPTY}. 완전히 빈 줄은 배너 줄뿐이다. */
	public static List<ItemStack> arrange(List<ItemStack> stacks) {
		List<ItemStack> out = new ArrayList<>();
		for (Section section : Section.values()) {
			List<ItemStack> own = stacks.stream()
					.filter(stack -> !stack.isEmpty() && sectionOf(stack.getItem()) == section).toList();
			if (own.isEmpty()) {
				continue;
			}
			pad(out);
			for (int i = 0; i < COLUMNS; i++) {
				out.add(ItemStack.EMPTY);
			}
			out.addAll(own);
		}
		return out;
	}

	private static void pad(List<ItemStack> out) {
		while (out.size() % COLUMNS != 0) {
			out.add(ItemStack.EMPTY);
		}
	}
}
