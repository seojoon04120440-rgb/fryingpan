package kr.fryingpan;

import java.util.List;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** 내구도가 없는 주방 토치. 우클릭을 누르는 동안 불꽃을 뿜는다. */
public class CulinaryTorchItem extends Item {
	public CulinaryTorchItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		// 재장전 중(아이템 쿨타임)에는 불이 나가지 않는다.
		if (hand != Hand.MAIN_HAND || user.getItemCooldownManager().isCoolingDown(user.getStackInHand(hand))) {
			return ActionResult.PASS;
		}
		user.setCurrentHand(hand);
		return ActionResult.CONSUME;
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.NONE;
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
			TorchFlame.tick(serverWorld, player, stack, getMaxUseTime(stack, user) - remainingUseTicks);
		}
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.flame").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.cook").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.bomb").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
