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

/**
 * 백식의 해체도: 태양을 품은 식칼. 대태도처럼 긴 참치 해체도. 평소에는 개기일식 문양의 칼집에 들어 있고,
 * 발도하는 동안 칠흑 칼날이 드러나며, 개기일식·궁극기 중에는 백은·황금 코로나 문양이 타오른다.
 */
public class EclipseItem extends Item {
	// custom_model_data 값 (items/eclipse_cleaver.json). SHEATHED 는 값 없음.
	public static final int SHEATHED = 0;
	public static final int DRAWN = 1;
	public static final int BLAZING = 2;

	public EclipseItem(Settings settings) {
		super(settings);
	}

	public static int look(ItemStack stack) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		Float value = data == null ? null : data.getFloat(0);
		return value == null ? SHEATHED : value.intValue();
	}

	/** 바뀔 때만 써서 아이템 동기화를 아낀다. */
	public static void setLook(ItemStack stack, int look) {
		if (look(stack) == look) {
			return;
		}
		if (look == SHEATHED) {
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
		if (world instanceof ServerWorld serverWorld) {
			return EclipseSkills.cross(serverWorld, user) ? ActionResult.SUCCESS : ActionResult.FAIL;
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && entity instanceof PlayerEntity player) {
			setLook(stack, EclipseSkills.lookOf(player, stack));
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary").formatted(Formatting.GOLD, Formatting.BOLD));
		for (int i = 1; i <= 4; i++) {
			tooltip.add(Text.translatable("tooltip.fryingpan.eclipse_lore" + i).formatted(Formatting.YELLOW, Formatting.ITALIC));
		}
		tooltip.add(Text.translatable("tooltip.fryingpan.eclipse_glory").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.eclipse_draw").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.eclipse_arc").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.eclipse_keys").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.eclipse_finale").formatted(Formatting.WHITE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary_info1").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary_info2").formatted(Formatting.GOLD));
	}
}
