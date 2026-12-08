package kr.soundwave;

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

/**
 * 보컬 (스테이지 마이크). 들고 다닐 때는 핸드헬드 마이크를 입에 대고 노래하고, 우클릭하면 그 자리에 마이크 스탠드를 세우고
 * 그 앞에 서서 노래한다. 스탠드에서: 좌클릭 보컬 연타, 우클릭 탭 샤우트, 우클릭 홀드 하이노트 → 떼면 넓게 휩쓰는 파동,
 * [H] 심포닉 보컬 피날레.
 */
public class VocalMicItem extends Item {
	public VocalMicItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND) {
			return ActionResult.PASS;
		}
		if (VocalSkills.standing(user)) {
			user.setCurrentHand(hand);
			return ActionResult.CONSUME;
		}
		if (world instanceof ServerWorld serverWorld) {
			return VocalSkills.deploy(serverWorld, user) ? ActionResult.CONSUME : ActionResult.FAIL;
		}
		return user.hasVehicle() ? ActionResult.PASS : ActionResult.CONSUME;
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
			VocalSkills.highNote(serverWorld, player, getMaxUseTime(stack, user) - remainingUseTicks);
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
			int held = getMaxUseTime(stack, user) - remainingUseTicks;
			if (held < VocalConfig.TAP_TICKS) {
				VocalSkills.shout(serverWorld, player);
			} else {
				VocalSkills.release(serverWorld, player);
			}
		}
		return true;
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		for (int i = 1; i <= 4; i++) {
			tooltip.add(Text.translatable("tooltip.soundwave.vocal.lore" + i).formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
		}
		tooltip.add(Text.empty());
		tooltip.add(DistortionGuitarItem.performance(stack)
				? Text.translatable("tooltip.soundwave.mode_performance").formatted(Formatting.AQUA)
				: Text.translatable("tooltip.soundwave.mode_battle").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.soundwave.vocal.role").formatted(Formatting.WHITE));
		tooltip.add(Text.translatable("tooltip.soundwave.vocal.carry").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.vocal.deploy").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.vocal.left").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.vocal.tap").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.vocal.hold").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.vocal.solo").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.soundwave.vocal.leave").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.mode_key").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.vocal.inspect").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.aim").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.party").formatted(Formatting.GREEN));
	}
}
