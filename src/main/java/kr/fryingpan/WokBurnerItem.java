package kr.fryingpan;

import java.util.List;

import net.minecraft.entity.Entity;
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

/** 업소용 중화 화구 캐논. 좌클릭 화구 후려치기, 우클릭을 누르는 동안 불기둥, F 화염 용오름. */
public class WokBurnerItem extends Item {
	public WokBurnerItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld && !WokSkills.usable(user)) {
			return ActionResult.FAIL;
		}
		user.setCurrentHand(hand);
		return ActionResult.CONSUME;
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player
				&& !WokSkills.spray(serverWorld, player, stack, getMaxUseTime(stack, user) - remainingUseTicks)) {
			player.stopUsingItem();
		}
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		// 불이 켜진 모습이 남아 있으면 끈다. (아이템을 옮기거나 다시 접속한 경우)
		if (!world.isClient && ModelFlag.isSet(stack) && !WokSkills.isLit(stack)) {
			ModelFlag.set(stack, false);
		}
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.NONE;
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.wok_mark").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.wok_smash").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.wok_spray").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.wok_storm").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
