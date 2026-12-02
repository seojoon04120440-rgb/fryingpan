package kr.fryingpan;

import java.util.List;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** 톱니 빵칼. 좌클릭 롱 스윕 슬라이스, 우클릭 소우-투스 커팅, F 퍼펙트 슬라이싱. */
public class BreadItem extends Item {
	public BreadItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld serverWorld) {
			return BreadSkills.saw(serverWorld, user) ? ActionResult.SUCCESS : ActionResult.FAIL;
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.bread_crust").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.bread_sweep").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.bread_saw").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.bread_slice").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
