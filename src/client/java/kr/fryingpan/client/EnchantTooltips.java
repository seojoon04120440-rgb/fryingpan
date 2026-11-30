package kr.fryingpan.client;

import java.util.ArrayList;
import java.util.List;

import kr.fryingpan.FryingPanMod;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** 전용 인챈트가 붙은 무기나 책은, Shift 를 누르면 각 인챈트가 무슨 효과인지 보여 준다. */
final class EnchantTooltips {
	private EnchantTooltips() {
	}

	static void register() {
		if (FabricLoader.getInstance().isModLoaded("enchdesc")) {
			return; // 인챈트 설명 모드가 있으면 같은 설명이 두 번 나오지 않게 맡긴다.
		}
		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			List<Text> descriptions = new ArrayList<>();
			for (RegistryEntry<Enchantment> entry : EnchantmentHelper.getEnchantments(stack).getEnchantments()) {
				RegistryKey<Enchantment> key = entry.getKey().orElse(null);
				if (key != null && key.getValue().getNamespace().equals(FryingPanMod.MOD_ID)) {
					descriptions.add(Text.literal("• ").append(entry.value().description()).append(": ")
							.append(Text.translatable("enchantment.fryingpan." + key.getValue().getPath() + ".desc"))
							.formatted(Formatting.GRAY));
				}
			}
			if (descriptions.isEmpty()) {
				return;
			}
			if (Screen.hasShiftDown()) {
				lines.add(Text.translatable("tooltip.fryingpan.enchant_title").formatted(Formatting.LIGHT_PURPLE));
				lines.addAll(descriptions);
			} else {
				lines.add(Text.translatable("tooltip.fryingpan.enchant_hint").formatted(Formatting.DARK_GRAY));
			}
		});
	}
}
