package kr.fryingpan;

import java.util.List;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** 서빙 벨: 바닥에 쓰면 손님을 부르고, 허공에 쓰면 단골 등급을 본다. */
public class ServiceBellItem extends Item {
	public ServiceBellItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		if (!(context.getPlayer() instanceof ServerPlayerEntity player)) {
			return ActionResult.SUCCESS;
		}
		BlockPos at = context.getBlockPos().offset(context.getSide());
		return Orders.call(player, Vec3d.ofBottomCenter(at)) ? ActionResult.SUCCESS : ActionResult.FAIL;
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (user instanceof ServerPlayerEntity player) {
			Orders.report(player);
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.service_bell").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.service_bell.rank").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.service_bell.serve").formatted(Formatting.GRAY));
	}
}
