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

/** 내구도가 없는 치즈 그레이터. 좌클릭 후려치기, 우클릭 강판 방패(+좌클릭 돌진), F 치즈 눈보라. */
public class GraterItem extends Item {
	public GraterItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld serverWorld) {
			if (!GraterSkills.usable(user) || GraterBlizzard.isActive(user)) {
				return ActionResult.FAIL;
			}
			GraterSkills.raise(serverWorld, user);
		}
		user.setCurrentHand(hand);
		return ActionResult.CONSUME;
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
			if (!GraterSkills.usable(player) || GraterBlizzard.isActive(player)) {
				player.stopUsingItem();
				return;
			}
			GraterSkills.deflectScan(serverWorld, player);
		}
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return 72000;
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.NONE;
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.grater_scrape").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.grater_guard").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.grater_bash").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.grater_blizzard").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
