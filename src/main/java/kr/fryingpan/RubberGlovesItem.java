package kr.fryingpan;

import java.util.List;
import java.util.function.Predicate;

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

/** 내구도가 없는 주방 고무장갑. 양손에 끼고 싸우며, 우클릭을 누르는 동안 가드한다. */
public class RubberGlovesItem extends Item {
	/** 클라이언트에서만 아는 "지금 가드할 수 없음" 상태. 클라이언트 초기화 때 채운다. */
	public static Predicate<PlayerEntity> clientBusy = player -> false;

	public RubberGlovesItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user) || GloveRush.isRushing(user)
				|| (world.isClient && clientBusy.test(user))) {
			return ActionResult.PASS;
		}
		user.setCurrentHand(hand);
		if (world instanceof ServerWorld serverWorld) {
			GloveGuard.startGuard(serverWorld, user);
		}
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
			GloveGuard.guardTick(serverWorld, player);
		}
	}

	@Override
	public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (attacker instanceof PlayerEntity player && player.getWorld() instanceof ServerWorld world) {
			GloveCombo.onHit(world, player, stack, target);
		}
		return super.postHit(stack, target, attacker);
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.boxing").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.weaving").formatted(Formatting.WHITE));
		tooltip.add(Text.translatable("tooltip.fryingpan.guard").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.rush").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
