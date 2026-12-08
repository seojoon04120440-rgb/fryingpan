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
 * 풀 드럼 세트. 들고 다닐 때는 두 스틱만 손에 쥐고, 우클릭하면 그 자리에 5기통 세트를 펼치고 의자에 앉는다.
 * 앉아서: 좌클릭 그루브, 우클릭 탭 크래시 브레이크, 우클릭 홀드 드럼 롤 → 떼면 더블 킥 & 초크, [H] 썬더러스 드럼 솔로.
 */
public class FullDrumKitItem extends Item {
	public FullDrumKitItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND) {
			return ActionResult.PASS;
		}
		if (DrumSkills.seated(user)) {
			user.setCurrentHand(hand);
			return ActionResult.CONSUME;
		}
		if (world instanceof ServerWorld serverWorld) {
			return DrumSkills.deploy(serverWorld, user) ? ActionResult.CONSUME : ActionResult.FAIL;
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
			DrumSkills.roll(serverWorld, player, getMaxUseTime(stack, user) - remainingUseTicks);
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
			int held = getMaxUseTime(stack, user) - remainingUseTicks;
			if (held < DrumConfig.TAP_TICKS) {
				DrumSkills.crash(serverWorld, player);
			} else {
				DrumSkills.choke(serverWorld, player);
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
			tooltip.add(Text.translatable("tooltip.soundwave.drum.lore" + i).formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
		}
		tooltip.add(Text.empty());
		tooltip.add(DistortionGuitarItem.performance(stack)
				? Text.translatable("tooltip.soundwave.mode_performance").formatted(Formatting.AQUA)
				: Text.translatable("tooltip.soundwave.mode_battle").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.soundwave.drum.passive").formatted(Formatting.WHITE));
		tooltip.add(Text.translatable("tooltip.soundwave.drum.ensemble").formatted(Formatting.WHITE));
		tooltip.add(Text.translatable("tooltip.soundwave.drum.carry").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.drum.deploy").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.drum.left").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.drum.tap").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.drum.hold").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.drum.solo").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.soundwave.drum.leave").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.mode_key").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.drum.inspect").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.party").formatted(Formatting.GREEN));
	}
}
