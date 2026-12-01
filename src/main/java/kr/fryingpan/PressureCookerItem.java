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
 * 업소용 압력솥. 좌클릭 뚜껑 배시, 우클릭을 누르고 있으면 압력을 모으고 떼면 증기 분출, F 안전밸브 해제.
 * 압력이 높을수록 모두 세지고, 높은 압력의 솥은 뜨겁게 달아오른다.
 */
public class PressureCookerItem extends Item {
	// custom_model_data 값 (items/pressure_cooker.json). COLD 는 값 없음.
	public static final int COLD = 0;
	public static final int HOT = 1;

	public PressureCookerItem(Settings settings) {
		super(settings);
	}

	public static int look(ItemStack stack) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		Float value = data == null ? null : data.getFloat(0);
		return value == null ? COLD : value.intValue();
	}

	/** 바뀔 때만 써서 아이템 동기화를 아낀다. */
	public static void setLook(ItemStack stack, int look) {
		if (look(stack) == look) {
			return;
		}
		if (look == COLD) {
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
		if (world instanceof ServerWorld && !PressureSkills.canCharge(user)) {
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
				&& !PressureSkills.charge(serverWorld, player, stack, getMaxUseTime(stack, user) - remainingUseTicks)) {
			player.stopUsingItem();
		}
	}

	@Override
	public boolean onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
		if (user instanceof PlayerEntity player && world instanceof ServerWorld serverWorld) {
			PressureSkills.chargeEnd(serverWorld, player, stack, getMaxUseTime(stack, user) - remainingUseTicks);
		}
		return false;
	}

	/** 상태에 맞는 모양을 유지한다. */
	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && entity instanceof PlayerEntity player) {
			setLook(stack, PressureSkills.lookOf(player, stack));
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.pressure_gauge").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.pressure_bash").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.pressure_release").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.pressure_overdrive").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
