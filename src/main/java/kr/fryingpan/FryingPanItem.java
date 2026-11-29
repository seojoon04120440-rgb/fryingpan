package kr.fryingpan;

import java.util.List;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.consume.UseAction;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

public class FryingPanItem extends Item {
	public FryingPanItem(Settings settings) {
		super(settings);
	}

	// ---- 우클릭 꾹 = 방패 ----
	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND) {
			return ActionResult.PASS;
		}
		user.setCurrentHand(hand);
		return ActionResult.CONSUME;
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.BLOCK;
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	// ---- 맞췄을 때 "깡!" ----
	@Override
	public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		float pitch = 1.5F + attacker.getRandom().nextFloat() * 0.3F;
		target.getWorld().playSound(null, target.getX(), target.getY(), target.getZ(),
				SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.45F, pitch);
		return true;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.block").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.special").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
