package kr.telekinesis.power;

import kr.telekinesis.registry.ModTags;
import net.minecraft.item.ItemStack;

/** 손에 든 도구가 염동 공명하는 등급 (태그 기반). */
public enum ToolResonance {
	NONE,
	IRON,
	DIAMOND,
	NETHERITE;

	public static ToolResonance of(ItemStack stack) {
		if (stack.isEmpty()) return NONE;
		if (stack.isIn(ModTags.RESONANT_NETHERITE)) return NETHERITE;
		if (stack.isIn(ModTags.RESONANT_DIAMOND)) return DIAMOND;
		if (stack.isIn(ModTags.RESONANT_IRON)) return IRON;
		return NONE;
	}
}
