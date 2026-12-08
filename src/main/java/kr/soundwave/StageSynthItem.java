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
 * 스테이지 신디사이저. 들고 다닐 때는 왼손에 미니 건반, 우클릭하면 그 자리에 X 스탠드와 61건반을 펼치고 그 앞에 서서 친다.
 * 펼쳐서: 좌클릭 스타카토 리프, 우클릭 탭 코드 스탭, 우클릭 홀드 글리산도 → 떼면 충격파, [H] 오버드라이브 신스 피날레.
 */
public class StageSynthItem extends Item {
	public StageSynthItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND) {
			return ActionResult.PASS;
		}
		if (SynthSkills.standing(user)) {
			user.setCurrentHand(hand);
			return ActionResult.CONSUME;
		}
		if (world instanceof ServerWorld serverWorld) {
			return SynthSkills.deploy(serverWorld, user) ? ActionResult.CONSUME : ActionResult.FAIL;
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
			SynthSkills.gliss(serverWorld, player, getMaxUseTime(stack, user) - remainingUseTicks);
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
			int held = getMaxUseTime(stack, user) - remainingUseTicks;
			if (held < SynthConfig.TAP_TICKS) {
				SynthSkills.stab(serverWorld, player);
			} else {
				SynthSkills.drop(serverWorld, player);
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
			tooltip.add(Text.translatable("tooltip.soundwave.synth.lore" + i).formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
		}
		tooltip.add(Text.empty());
		tooltip.add(DistortionGuitarItem.performance(stack)
				? Text.translatable("tooltip.soundwave.mode_performance").formatted(Formatting.AQUA)
				: Text.translatable("tooltip.soundwave.mode_battle").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.soundwave.synth.ensemble").formatted(Formatting.WHITE));
		tooltip.add(Text.translatable("tooltip.soundwave.synth.carry").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.synth.deploy").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.synth.left").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.synth.tap").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.synth.hold").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.synth.solo").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.soundwave.synth.leave").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.mode_key").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.synth.inspect").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.aim").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.party").formatted(Formatting.GREEN));
	}
}
