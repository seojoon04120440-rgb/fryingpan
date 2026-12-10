package kr.relic.registry;

import kr.relic.RelicMod;
import kr.relic.blade.BladeData;
import kr.relic.blade.BladeProgress;
import kr.relic.blade.BladeStage;
import kr.relic.blade.EvolutionPath;
import kr.relic.blade.RelicBladeItem;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

/** 아이템과 크리에이티브 탭 */
public final class RelicItems {
	public static Item RELIC_BLADE;
	/** 3D 환영(디스플레이 엔티티)에 쓰는 보이지 않는 아이템. 크리에이티브 탭에 없음 */
	public static Item PHANTOM;

	public static final RegistryKey<ItemGroup> GROUP = RegistryKey.of(RegistryKeys.ITEM_GROUP, RelicMod.id("main"));

	private RelicItems() {
	}

	public static void register() {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, RelicMod.id("relic_blade"));
		RELIC_BLADE = Registry.register(Registries.ITEM, key, new RelicBladeItem(new Item.Settings().registryKey(key)
				.maxCount(1).rarity(Rarity.EPIC).fireproof()
				.component(RelicComponents.BLADE, BladeData.DEFAULT)
				.attributeModifiers(BladeProgress.attributesFor(BladeStage.DORMANT))));

		RegistryKey<Item> phantomKey = RegistryKey.of(RegistryKeys.ITEM, RelicMod.id("phantom"));
		PHANTOM = Registry.register(Registries.ITEM, phantomKey, new Item(new Item.Settings().registryKey(phantomKey).maxCount(1)));

		Registry.register(Registries.ITEM_GROUP, GROUP, FabricItemGroup.builder()
				.icon(() -> new ItemStack(RELIC_BLADE))
				.displayName(Text.translatable("itemGroup.relicblade"))
				.entries((context, entries) -> {
					// 단계별로 하나씩, Lv.4 는 분기 셋 (모델 확인·테스트용)
					for (BladeStage stage : BladeStage.values()) {
						if (stage == BladeStage.ASCENDED || stage == BladeStage.ZENITH) {
							for (EvolutionPath path : EvolutionPath.values()) {
								entries.add(stackAt(stage, path));
							}
						} else {
							entries.add(stackAt(stage));
						}
					}
				})
				.build());
	}

	/** 해당 단계의 검 (XP 0). Lv.4 는 극딜 분기 */
	public static ItemStack stackAt(BladeStage stage) {
		return stackAt(stage, EvolutionPath.FURY);
	}

	/** 해당 단계의 검. Lv.4 면 분기를 정한다 */
	public static ItemStack stackAt(BladeStage stage, EvolutionPath path) {
		ItemStack stack = new ItemStack(RELIC_BLADE);
		BladeData data = BladeData.DEFAULT.withLevel(stage.level);
		if (stage.level >= BladeStage.ASCENDED.level) {
			data = data.withPath(path);
		}
		BladeProgress.set(stack, data);
		return stack;
	}
}
