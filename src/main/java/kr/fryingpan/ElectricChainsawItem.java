package kr.fryingpan;

import java.util.List;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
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

/**
 * 정육용 전동 전기톱. 좌클릭 헤비 슬래시, 우클릭을 누르고 있으면 풀 스로틀 그라인드, F 오버드라이브 리퍼.
 * 맞힐수록 모터 RPM 이 올라 빠르고 아프게 돈다.
 */
public class ElectricChainsawItem extends Item {
	// custom_model_data 값 (items/electric_chainsaw.json). IDLE 은 값 없음.
	public static final int IDLE = 0;
	public static final int SPIN = 1;    // 체인이 도는 중
	public static final int TURBO = 2;   // 번져 보일 만큼 빠른 체인

	public ElectricChainsawItem(Settings settings) {
		super(settings);
	}

	public static int look(ItemStack stack) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		Float value = data == null ? null : data.getFloat(0);
		return value == null ? IDLE : value.intValue();
	}

	/** 바뀔 때만 써서 아이템 동기화를 아낀다. */
	public static void setLook(ItemStack stack, int look) {
		if (look(stack) == look) {
			return;
		}
		if (look == IDLE) {
			stack.remove(DataComponentTypes.CUSTOM_MODEL_DATA);
		} else {
			stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
					new CustomModelDataComponent(List.of((float) look), List.of(), List.of(), List.of()));
		}
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld && !ChainsawSkills.canGrind(user)) {
			return ActionResult.FAIL;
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
		if (world instanceof ServerWorld serverWorld && user instanceof PlayerEntity player
				&& !ChainsawSkills.grind(serverWorld, player, stack, getMaxUseTime(stack, user) - remainingUseTicks)) {
			player.stopUsingItem();
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (user instanceof PlayerEntity player && !world.isClient) {
			ChainsawSkills.grindEnd(player);
		}
		return false;
	}

	/** 상태에 맞는 모양을 유지한다. (서버가 갑자기 꺼져 남은 모양도 되돌린다) */
	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && entity instanceof PlayerEntity player) {
			setLook(stack, ChainsawSkills.lookOf(player, stack));
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.chainsaw_rpm").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.chainsaw_slash").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.chainsaw_grind").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.chainsaw_reaper").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
