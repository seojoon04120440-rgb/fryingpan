package kr.fryingpan;

import java.util.List;

import net.minecraft.entity.Entity;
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

/** 내구도가 없는 주방 집게. 집고, 뒤집고, 붙잡는다. */
public class KitchenTongsItem extends Item {
	public KitchenTongsItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld serverWorld) {
			TongsSkills.rightClick(serverWorld, user);
		}
		return ActionResult.CONSUME; // 팔 휘두르기 대신 전용 모션을 쓴다
	}

	@Override
	public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (attacker instanceof PlayerEntity player && player.getWorld() instanceof ServerWorld world) {
			TongsSkills.pinch(world, player, target);
		}
		return super.postHit(stack, target, attacker);
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && ModelFlag.isSet(stack)
				&& !(selected && entity instanceof PlayerEntity player && TongsSkills.wantsClosed(player))) {
			ModelFlag.set(stack, false);
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.pinch").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.flip").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.grab").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
