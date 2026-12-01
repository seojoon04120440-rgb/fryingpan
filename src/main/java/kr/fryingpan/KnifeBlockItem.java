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

/** 내구도가 없는 원목 나이프 블록. 좌클릭 식칼 투척, 우클릭 부채꼴 5연발, F 블레이드 레인. */
public class KnifeBlockItem extends Item {
	/** 모델에 꽂혀 보이는 손잡이 수 */
	public static final int HANDLES = 8;
	// custom_model_data 값 (items/knife_block.json). 1~9 는 손잡이 0~8개, 값이 없으면 가득 찬 블록
	public static final int CHEF_KNIFE = 10;
	public static final int PARING_KNIFE = 11;
	public static final int BREAD_KNIFE = 12;

	public KnifeBlockItem(Settings settings) {
		super(settings);
	}

	public static int look(ItemStack stack) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		Float value = data == null ? null : data.getFloat(0);
		return value == null ? 0 : value.intValue();
	}

	/** 모델에 보이는 손잡이 수 */
	public static int shownHandles(ItemStack stack) {
		int look = look(stack);
		return look >= 1 && look <= HANDLES + 1 ? look - 1 : HANDLES;
	}

	/** 남은 칼에 맞춰 손잡이를 보여 준다. 바뀔 때만 써서 아이템 동기화를 아낀다. */
	static void show(ItemStack stack, int knives, int slots) {
		int handles = Math.min(HANDLES, (knives * HANDLES + slots - 1) / slots);
		if (shownHandles(stack) == handles) {
			return;
		}
		if (handles == HANDLES) {
			stack.remove(DataComponentTypes.CUSTOM_MODEL_DATA);
		} else {
			set(stack, handles + 1);
		}
	}

	private static void set(ItemStack stack, int look) {
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of((float) look), List.of(), List.of(), List.of()));
	}

	/** 날아가는 식칼의 모양 */
	public static ItemStack knife(int look) {
		ItemStack stack = new ItemStack(FryingPanMod.KNIFE_BLOCK);
		set(stack, look);
		return stack;
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld && !KnifeSkills.fan(user)) {
			return ActionResult.FAIL;
		}
		return ActionResult.CONSUME;
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && entity instanceof PlayerEntity player && selected && player.getMainHandStack() == stack) {
			KnifeSkills.refresh(player);
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.knife_chain").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.knife_throw").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.knife_fan").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.knife_rain").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
