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

/** 토스터기 유탄발사기. 좌클릭 유도 토스트, 우클릭을 모았다 놓으면 2연발, F 식빵 유성우. */
public class ToasterItem extends Item {
	public ToasterItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld && !ToastSkills.startCharge(user)) {
			return ActionResult.FAIL;
		}
		user.setCurrentHand(hand);
		return ActionResult.CONSUME;
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player
				&& getMaxUseTime(stack, user) - remainingUseTicks == ToastConfig.CHARGE_TICKS) {
			ToastSkills.charged(serverWorld, player);
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		int used = getMaxUseTime(stack, user) - remainingUseTicks;
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player
				&& used >= ToastConfig.CHARGE_MIN) {
			ToastSkills.burst(serverWorld, player, stack, used);
			return true;
		}
		return false;
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		// 열선이 달아오른 모습이 남아 있으면 식힌다. (아이템을 옮기거나 다시 접속한 경우)
		if (!world.isClient && ModelFlag.isSet(stack) && !ToastSkills.isHot(stack)) {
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
		tooltip.add(Text.translatable("tooltip.fryingpan.toast_shot").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.toast_burst").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.toast_rain").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.drop.toaster_launcher").formatted(Formatting.GREEN));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
