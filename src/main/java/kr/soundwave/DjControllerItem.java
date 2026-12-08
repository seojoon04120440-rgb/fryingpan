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
 * DJ 컨트롤러 & 런치패드. 들고 다닐 때는 왼손에 8x8 런치패드, 우클릭하면 그 자리에 스탠드 위 듀얼 조그 DJ 컨트롤러를 펼치고
 * 그 앞에 서서 플레이한다. 펼쳐서: 좌클릭 비트 루프 레이어링, 우클릭 탭 턴테이블 스크래치, 우클릭 홀드 빌드업 → 떼면 비트 드롭,
 * [H] 헤드라이너 라이브 드롭.
 */
public class DjControllerItem extends Item {
	public DjControllerItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND) {
			return ActionResult.PASS;
		}
		if (DjSkills.standing(user)) {
			user.setCurrentHand(hand);
			return ActionResult.CONSUME;
		}
		if (world instanceof ServerWorld serverWorld) {
			return DjSkills.deploy(serverWorld, user) ? ActionResult.CONSUME : ActionResult.FAIL;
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
			DjSkills.buildup(serverWorld, player, getMaxUseTime(stack, user) - remainingUseTicks);
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
			int held = getMaxUseTime(stack, user) - remainingUseTicks;
			if (held < DjConfig.TAP_TICKS) {
				DjSkills.scratch(serverWorld, player);
			} else {
				DjSkills.drop(serverWorld, player);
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
			tooltip.add(Text.translatable("tooltip.soundwave.dj.lore" + i).formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
		}
		tooltip.add(Text.empty());
		tooltip.add(DistortionGuitarItem.performance(stack)
				? Text.translatable("tooltip.soundwave.mode_performance").formatted(Formatting.AQUA)
				: Text.translatable("tooltip.soundwave.mode_battle").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.soundwave.dj.role").formatted(Formatting.WHITE));
		tooltip.add(Text.translatable("tooltip.soundwave.dj.carry").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.dj.deploy").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.dj.left").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.dj.tap").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.dj.hold").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.dj.solo").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.soundwave.dj.leave").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.mode_key").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.dj.inspect").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.soundwave.aim").formatted(Formatting.DARK_GRAY));
		tooltip.add(Text.translatable("tooltip.soundwave.party").formatted(Formatting.GREEN));
	}
}
