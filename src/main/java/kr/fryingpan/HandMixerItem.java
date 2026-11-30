package kr.fryingpan;

import java.util.List;

import net.minecraft.entity.Entity;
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

/** 내구도가 없는 전기 핸드믹서. 연타 무기이고, 우클릭을 누르는 동안 적을 빨아들인다. */
public class HandMixerItem extends Item {
	public HandMixerItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || user.getItemCooldownManager().isCoolingDown(user.getStackInHand(hand))) {
			return ActionResult.PASS;
		}
		user.setCurrentHand(hand);
		if (world instanceof ServerWorld serverWorld) {
			MixerSkills.startVortex(serverWorld, user);
		}
		return ActionResult.CONSUME;
	}

	@Override
	public UseAction getUseAction(ItemStack stack) {
		return UseAction.NONE;
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return MixerConfig.VORTEX_MAX_TICKS;
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player) {
			MixerSkills.vortexTick(serverWorld, player, stack, getMaxUseTime(stack, user) - remainingUseTicks);
		}
	}

	@Override
	public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		if (attacker instanceof PlayerEntity player && player.getWorld() instanceof ServerWorld world) {
			MixerSkills.onMeleeHit(world, player, stack, target);
		}
		return super.postHit(stack, target, attacker);
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		// 손에서 내려놓았거나 서버가 꺼졌다 켜진 뒤에 "도는 중" 표시가 남지 않게 한다.
		if (!world.isClient && ModelFlag.isSet(stack)
				&& !(selected && entity instanceof PlayerEntity player && MixerSkills.isSpinning(player))) {
			ModelFlag.set(stack, false);
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false; // 거품기가 돌기 시작하거나 멈출 때 손이 출렁이지 않게
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.combo").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.vortex").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.turbo").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.drop.hand_mixer").formatted(Formatting.GREEN));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
