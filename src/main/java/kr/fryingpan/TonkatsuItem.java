package kr.fryingpan;

import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** 바삭한 수제 돈까스. 먹으면 "든든한 한 끼" */
public class TonkatsuItem extends Item {
	public TonkatsuItem(Settings settings) {
		super(settings);
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.hearty").formatted(Formatting.GOLD));
	}
}
