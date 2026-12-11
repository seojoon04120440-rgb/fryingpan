package kr.telekinesis.registry;

import kr.telekinesis.TelekinesisMod;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;

/** 데이터팩으로 늘릴 수 있는 태그. 다른 모드 도구도 여기에 넣으면 조종 가능. */
public final class ModTags {
	public static final TagKey<Item> RESONANT_IRON = item("resonant_tools/iron");
	public static final TagKey<Item> RESONANT_DIAMOND = item("resonant_tools/diamond");
	public static final TagKey<Item> RESONANT_NETHERITE = item("resonant_tools/netherite");

	/** 보스 등 절대 들 수 없는 엔티티. */
	public static final TagKey<EntityType<?>> UNGRABBABLE =
			TagKey.of(RegistryKeys.ENTITY_TYPE, TelekinesisMod.id("ungrabbable"));

	private ModTags() {
	}

	private static TagKey<Item> item(String path) {
		return TagKey.of(RegistryKeys.ITEM, TelekinesisMod.id(path));
	}
}
