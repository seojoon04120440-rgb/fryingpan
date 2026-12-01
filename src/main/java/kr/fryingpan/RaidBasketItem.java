package kr.fryingpan;

import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

/** 미끼 바구니: 바닥에 놓으면 식재료 몬스터 습격이 시작된다. */
public class RaidBasketItem extends Item {
	public RaidBasketItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		if (!(context.getPlayer() instanceof ServerPlayerEntity player)) {
			return ActionResult.SUCCESS;
		}
		BlockPos at = context.getBlockPos().offset(context.getSide());
		if (!Raids.start(player, at)) {
			return ActionResult.FAIL;
		}
		context.getStack().decrementUnlessCreative(1, player);
		return ActionResult.SUCCESS;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.raid_basket").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.raid_basket.warning").formatted(Formatting.RED));
	}
}
