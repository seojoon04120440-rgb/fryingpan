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
 * 콘서트 바이올린. 왼쪽 어깨와 턱 사이에 끼우고 오른손 활을 브리지 위 현에 대고 앞뒤로 긋는다 (휘두르지 않는다).
 * 좌클릭 스피카토, 우클릭 탭 피치카토, 우클릭 홀드 레가토 크레셴도 → 떼면 꿰뚫는 선율 파동, [H] 파가니니 카덴차.
 */
public class ConcertViolinItem extends Item {
	public ConcertViolinItem(Settings settings) {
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
			ViolinSkills.legato(serverWorld, player, getMaxUseTime(stack, user) - remainingUseTicks);
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
			int held = getMaxUseTime(stack, user) - remainingUseTicks;
			if (held < ViolinConfig.TAP_TICKS) {
				ViolinSkills.pizzicato(serverWorld, player);
			} else {
				ViolinSkills.release(serverWorld, player);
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
			tooltip.add(Text.translatable("tooltip.soundwave.violin.lore" + i).formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
		}
		tooltip.add(Text.empty());
		tooltip.add(DistortionGuitarItem.performance(stack)
				? Text.translatable("tooltip.soundwave.mode_performance").formatted(Formatting.AQUA)
				: Text.translatable("tooltip.soundwave.mode_battle").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.soundwave.violin.role").formatted(Formatting.WHITE));
		tooltip.add(Text.translatable("tooltip.soundwave.violin.left").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.violin.tap").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.violin.hold").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.violin.solo").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.soundwave.mode_key").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.violin.inspect").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.aim").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.party").formatted(Formatting.GREEN));
	}
}
