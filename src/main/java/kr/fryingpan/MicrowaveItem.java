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

/** 전자레인지 캐논. 좌클릭 펄스 샷, 우클릭을 누르는 동안 관통 빔, F 은박지 투입. */
public class MicrowaveItem extends Item {
	public MicrowaveItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld && !MicrowaveSkills.canBeam(user)) {
			return ActionResult.FAIL;
		}
		user.setCurrentHand(hand);
		return ActionResult.CONSUME;
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player
				&& !MicrowaveSkills.beam(serverWorld, player, stack)) {
			player.stopUsingItem();
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (world instanceof ServerWorld && user instanceof PlayerEntity player) {
			MicrowaveSkills.stopBeam(player);
		}
		return true;
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (world instanceof ServerWorld serverWorld) {
			// 달아오른 모습이 남아 있으면 식힌다. (아이템을 옮기거나 다시 접속한 경우)
			if (ModelFlag.isSet(stack) && !MicrowaveSkills.isHot(stack)) {
				ModelFlag.set(stack, false);
			}
			if (selected && entity instanceof PlayerEntity player) {
				MicrowaveSkills.hum(serverWorld, player);
			}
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
		tooltip.add(Text.translatable("tooltip.fryingpan.microwave_pulse").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.microwave_beam").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.microwave_overheat").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.microwave_foil").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
