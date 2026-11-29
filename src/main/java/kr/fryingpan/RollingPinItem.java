package kr.fryingpan;

import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** 내구도가 없는 밀대. 공격은 GiantRoll, 특수공격은 PinPress 가 처리한다. */
public class RollingPinItem extends Item {
	public RollingPinItem(Settings settings) {
		super(settings);
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.roll").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.press").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
