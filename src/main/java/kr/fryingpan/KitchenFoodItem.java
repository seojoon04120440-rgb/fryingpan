package kr.fryingpan;

import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** 모드의 음식. 식재료는 얻는 법을, 완성 요리는 먹었을 때의 효과를 툴팁에 적는다. */
public class KitchenFoodItem extends Item {
	private final String tooltipKey;
	private final Formatting color;

	public KitchenFoodItem(Settings settings, String tooltipKey, Formatting color) {
		super(settings);
		this.tooltipKey = tooltipKey;
		this.color = color;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable(this.tooltipKey).formatted(this.color));
	}
}
