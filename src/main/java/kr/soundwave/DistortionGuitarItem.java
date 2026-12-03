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
 * 디스토션 일렉기타. 휘두르지 않고 스트랩을 멘 채 연주한다.
 * 좌클릭 파워코드, 우클릭 탭 피치 하모닉스, 우클릭 홀드 팜 뮤트 → 떼면 초크 벤딩, [H] 오버드라이브 솔로.
 */
public class DistortionGuitarItem extends Item {
	public DistortionGuitarItem(Settings settings) {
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
			GuitarSkills.chug(serverWorld, player, getMaxUseTime(stack, user) - remainingUseTicks);
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
			int held = getMaxUseTime(stack, user) - remainingUseTicks;
			if (held < GuitarConfig.TAP_TICKS) {
				GuitarSkills.pinch(serverWorld, player);
			} else {
				GuitarSkills.choke(serverWorld, player);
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
			tooltip.add(Text.translatable("tooltip.soundwave.lore" + i).formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
		}
		tooltip.add(Text.empty());
		tooltip.add(Text.translatable("tooltip.soundwave.passive").formatted(Formatting.WHITE));
		tooltip.add(Text.translatable("tooltip.soundwave.left").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.tap").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.hold").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.solo").formatted(Formatting.GOLD));
	}
}
