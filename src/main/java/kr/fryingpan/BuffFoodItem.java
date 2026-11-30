package kr.fryingpan;

import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** 먹으면 버프가 붙는 완성 요리. 툴팁에 효과를 적는다. */
public class BuffFoodItem extends Item {
	private final String tooltipKey;

	public BuffFoodItem(Settings settings, String tooltipKey) {
		super(settings);
		this.tooltipKey = tooltipKey;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable(this.tooltipKey).formatted(Formatting.GOLD));
	}
}
