package kr.fryingpan;

import java.util.List;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** 내구도가 없는 밀대. 좌클릭은 GiantRoll, 우클릭은 PinSpin, 특수공격은 PinPress 가 처리한다. */
public class RollingPinItem extends Item {
	public RollingPinItem(Settings settings) {
		super(settings);
	}

	// ---- 우클릭: 빙글빙글 휘두르기 ----
	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || user.getItemCooldownManager().isCoolingDown(user.getStackInHand(hand))) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld serverWorld) {
			PinSpin.start(serverWorld, user);
		}
		return ActionResult.CONSUME; // 바닐라 휘두르기 모션 대신 전용 모션을 쓴다.
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.roll").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.spin").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.press").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
