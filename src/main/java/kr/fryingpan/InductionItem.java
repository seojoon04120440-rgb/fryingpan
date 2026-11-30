package kr.fryingpan;

import java.util.List;

import net.minecraft.entity.LivingEntity;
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

/** 내구도가 없는 1구 인덕션. 좌클릭 배쉬, 우클릭 EMP 펄스, F 오버드라이브. */
public class InductionItem extends Item {
	public InductionItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld serverWorld) {
			InductionSkills.pulse(serverWorld, user, user.getStackInHand(hand));
		}
		return ActionResult.CONSUME;
	}

	@Override
	public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (attacker instanceof PlayerEntity player && player.getWorld() instanceof ServerWorld world
				&& Strikes.weapon == null) {
			InductionSkills.onMeleeHit(world, player, stack, target);
		}
		return super.postHit(stack, target, attacker);
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.bash").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.power").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.pulse").formatted(Formatting.AQUA));
		tooltip.add(Text.translatable("tooltip.fryingpan.overdrive").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
