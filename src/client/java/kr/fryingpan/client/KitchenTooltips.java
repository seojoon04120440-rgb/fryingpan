package kr.fryingpan.client;

import kr.fryingpan.FryingPanMod;
import kr.fryingpan.KitchenMaterials;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

/** 무기에는 시너지 설명을, 셰프 방어구에는 세트 효과를 덧붙인다. */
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
			if (stack.isOf(KitchenMaterials.CHEF_HAT) || stack.isOf(KitchenMaterials.CHEF_JACKET)
					|| stack.isOf(KitchenMaterials.CHEF_PANTS) || stack.isOf(KitchenMaterials.CHEF_BOOTS)
					|| stack.isOf(KitchenMaterials.MASTER_CHEF_HAT)) {
				lines.add(Math.min(1, lines.size()),
						Text.translatable("tooltip.fryingpan.chef_set").formatted(Formatting.GOLD));
				if (stack.isOf(KitchenMaterials.MASTER_CHEF_HAT)) {
					lines.add(Math.min(2, lines.size()),
							Text.translatable("tooltip.fryingpan.master_set").formatted(Formatting.LIGHT_PURPLE));
				}
			}
		});
	}
}
