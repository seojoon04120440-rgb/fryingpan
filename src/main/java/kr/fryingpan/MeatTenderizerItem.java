package kr.fryingpan;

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

/** 내구도가 없는 육망치. 좌클릭 2연타, 우클릭을 모았다 놓으면 지진 스매시, F 다짐 러시. */
public class MeatTenderizerItem extends Item {
	public MeatTenderizerItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user) || HammerSkills.isRushing(user)) {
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
			HammerSkills.chargeTick(serverWorld, player, getMaxUseTime(stack, user) - remainingUseTicks);
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player
				&& getMaxUseTime(stack, user) - remainingUseTicks >= HammerConfig.CHARGE_TICKS) {
			HammerSkills.quake(serverWorld, player, stack);
			return true;
		}
		return false;
	}

	@Override
	public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (attacker instanceof PlayerEntity player && player.getWorld() instanceof ServerWorld world
				&& Strikes.weapon == null) {
			HammerSkills.onMeleeHit(world, player, stack, target);
		}
		return super.postHit(stack, target, attacker);
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.mince").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.tenderize").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.quake").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.rush100").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.drop.meat_tenderizer").formatted(Formatting.GREEN));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
