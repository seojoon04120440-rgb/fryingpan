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

/** 내구도가 없는 피자 커터 톱날창. 좌클릭 찌르기·긁어베기, 우클릭 휠 돌진, F 부메랑 메가 커터. */
public class PizzaCutterItem extends Item {
	// custom_model_data 값 (items/pizza_cutter.json). NORMAL 은 값 없음.
	public static final int NORMAL = 0;
	public static final int TURBO = 1;   // 날이 풀가속
	public static final int HANDLE = 2;  // 날을 던진 뒤의 자루
	public static final int WHEEL = 3;   // 날아가는 날

	public PizzaCutterItem(Settings settings) {
		super(settings);
	}

	public static int look(ItemStack stack) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		Float value = data == null ? null : data.getFloat(0);
		return value == null ? NORMAL : value.intValue();
	}

	/** 바뀔 때만 써서 아이템 동기화를 아낀다. */
	public static void setLook(ItemStack stack, int look) {
		if (look(stack) == look) {
			return;
		}
		if (look == NORMAL) {
			stack.remove(DataComponentTypes.CUSTOM_MODEL_DATA);
		} else {
			stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
					new CustomModelDataComponent(List.of((float) look), List.of(), List.of(), List.of()));
		}
	}

	public static ItemStack shape(int look) {
		ItemStack stack = new ItemStack(FryingPanMod.PIZZA_CUTTER);
		setLook(stack, look);
		return stack;
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld && !PizzaSkills.dash(user)) {
			return ActionResult.FAIL;
		}
		return ActionResult.CONSUME;
	}

	/** 걸으면 토크가 쌓이고, 상태에 맞는 모양을 유지한다. (서버가 갑자기 꺼져 남은 모양도 되돌린다) */
	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && entity instanceof PlayerEntity player) {
			if (selected && player.getMainHandStack() == stack) {
				PizzaSkills.walk(player);
			}
			setLook(stack, PizzaSkills.lookOf(player, stack));
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.pizza_torque").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.pizza_slash").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.pizza_dash").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.pizza_finale").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
