package kr.telekinesis.power;

import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** 브레이슬릿 코어 등급. 숙련도와 함께 해금 조건이 된다. */
public enum CoreTier {
	AMETHYST("amethyst", Formatting.LIGHT_PURPLE),
	DIAMOND("diamond", Formatting.AQUA),
	NETHERITE("netherite", Formatting.DARK_PURPLE);

	public final String id;
	public final Formatting color;

	CoreTier(String id, Formatting color) {
		this.id = id;
		this.color = color;
	}

	public boolean atLeast(CoreTier other) {
		return ordinal() >= other.ordinal();
	}

	public Text displayName() {
		return Text.translatable("core.telekinesis." + id).formatted(color);
	}

	public static CoreTier byOrdinal(int i) {
		CoreTier[] v = values();
		return i >= 0 && i < v.length ? v[i] : null;
	}
}
