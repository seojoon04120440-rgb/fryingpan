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
 * 알토 색소폰. 넥 스트랩으로 몸 앞에 걸고 두 손으로 쥐어 마우스피스를 입에 물고 분다 (휘두르지 않는다).
 * 좌클릭 스타카토 브라스 샷, 우클릭 탭 브라스 블래스트, 우클릭 홀드 오버블로우 → 떼면 밀어내는 선율 파동, [H] 알토 브라스 피날레.
 */
public class AltoSaxophoneItem extends Item {
	public AltoSaxophoneItem(Settings settings) {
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
			AltoSaxSkills.overblow(serverWorld, player, getMaxUseTime(stack, user) - remainingUseTicks);
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
			int held = getMaxUseTime(stack, user) - remainingUseTicks;
			if (held < AltoSaxConfig.TAP_TICKS) {
				AltoSaxSkills.blast(serverWorld, player);
			} else {
				AltoSaxSkills.wave(serverWorld, player);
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
			tooltip.add(Text.translatable("tooltip.soundwave.alto_sax.lore" + i).formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
		}
		tooltip.add(Text.empty());
		tooltip.add(DistortionGuitarItem.performance(stack)
				? Text.translatable("tooltip.soundwave.mode_performance").formatted(Formatting.AQUA)
				: Text.translatable("tooltip.soundwave.mode_battle").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.soundwave.alto_sax.role").formatted(Formatting.WHITE));
		tooltip.add(Text.translatable("tooltip.soundwave.alto_sax.left").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.alto_sax.tap").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.alto_sax.hold").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.alto_sax.solo").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.soundwave.mode_key").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.alto_sax.inspect").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.aim").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.party").formatted(Formatting.GREEN));
	}
}
