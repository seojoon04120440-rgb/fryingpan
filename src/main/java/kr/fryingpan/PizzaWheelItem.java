package kr.fryingpan;

import java.util.List;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.Entity;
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

/** 피자 커터 휠. 좌클릭 퀵 휠 슬래시, 우클릭 짧은 대시 컷, F 초고속 휠 셰레더. (톱날창과는 다른 근접 무기) */
public class PizzaWheelItem extends Item {
	// custom_model_data 값 (items/pizza_wheel.json). IDLE 은 값 없음.
	public static final int IDLE = 0;
	public static final int SPIN = 1;    // 돌아가는 휠
	public static final int TURBO = 2;   // 번져 보일 만큼 빠른 휠
	public static final int GHOST = 3;   // 셰레더 때 둘레를 도는 휠만

	public PizzaWheelItem(Settings settings) {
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

	static ItemStack ghost() {
		ItemStack stack = new ItemStack(FryingPanMod.PIZZA_WHEEL);
		setLook(stack, GHOST);
		return stack;
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld && !WheelSkills.dash(user)) {
			return ActionResult.FAIL;
		}
		return ActionResult.CONSUME;
	}

	/** 상태에 맞는 모양을 유지한다. (서버가 갑자기 꺼져 남은 모양도 되돌린다) */
	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && entity instanceof PlayerEntity player) {
			setLook(stack, WheelSkills.lookOf(player, stack));
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.wheel_stacks").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.wheel_slash").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.wheel_dash").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.wheel_shred").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
