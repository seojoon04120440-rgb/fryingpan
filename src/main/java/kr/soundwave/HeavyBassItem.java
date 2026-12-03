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
 * 4현 헤비 베이스. 휘두르지 않고 스트랩을 멘 채 연주한다.
 * 좌클릭 그루브, 우클릭 탭 슬랩 & 팝, 우클릭 홀드 슬랩 연타 파동 → 떼면 서브 드롭, [H] 딥 그루브.
 */
public class HeavyBassItem extends Item {
	public HeavyBassItem(Settings settings) {
		super(settings);
	}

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
		return UseAction.NONE;
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
			BassSkills.pulse(serverWorld, player, getMaxUseTime(stack, user) - remainingUseTicks);
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
			int held = getMaxUseTime(stack, user) - remainingUseTicks;
			if (held < BassConfig.TAP_TICKS) {
				BassSkills.slap(serverWorld, player);
			} else {
				BassSkills.subDrop(serverWorld, player);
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
		for (int i = 1; i <= 4; i++) { // 다크 록 판타지 서사 4줄
			tooltip.add(Text.translatable("tooltip.soundwave.bass.lore" + i).formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
		}
		tooltip.add(Text.empty());
		tooltip.add(DistortionGuitarItem.performance(stack)
				? Text.translatable("tooltip.soundwave.mode_performance").formatted(Formatting.AQUA)
				: Text.translatable("tooltip.soundwave.mode_battle").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.soundwave.bass.passive").formatted(Formatting.WHITE));
		tooltip.add(Text.translatable("tooltip.soundwave.bass.ensemble").formatted(Formatting.WHITE));
		tooltip.add(Text.translatable("tooltip.soundwave.bass.left").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.bass.tap").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.bass.hold").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.bass.solo").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.soundwave.mode_key").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.bass.inspect").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.aim").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.party").formatted(Formatting.GREEN));
		tooltip.add(Text.translatable("tooltip.soundwave.bass.bag").formatted(Formatting.DARK_GRAY));
	}
}
