package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

/** 무기 툴팁에 시너지 설명을 덧붙인다. */
final class KitchenTooltips {
	private KitchenTooltips() {
	}

	static void register() {
		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			Identifier id = Registries.ITEM.getId(stack.getItem());
			if (!id.getNamespace().equals(FryingPanMod.MOD_ID)) {
				return;
			}
			String synergy = "tooltip.fryingpan.synergy." + id.getPath();
			if (net.minecraft.client.resource.language.I18n.hasTranslation(synergy)) {
				lines.add(Math.min(1, lines.size()), Text.translatable(synergy).formatted(Formatting.DARK_AQUA));
			}
		});
	}
}
