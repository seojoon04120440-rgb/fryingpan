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
 * 멸망의 모래시계. 좌클릭 크로노 스트라이크, 우클릭 템포럴 슬로우, 전용 키 5개와 F 종말의 시각.
 * 반전해 가속하면 모래가 거꾸로 흐르고, 종말의 시각에는 유리가 갈라져 검은 모래가 쏟아진다.
 */
public class HourglassItem extends Item {
	// custom_model_data 값 (items/hourglass_ruin.json). PLAIN 은 값 없음.
	public static final int PLAIN = 0;
	public static final int INVERTED = 1;
	public static final int RUIN = 2;

	public HourglassItem(Settings settings) {
		super(settings);
	}

	public static int look(ItemStack stack) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		Float value = data == null ? null : data.getFloat(0);
		return value == null ? PLAIN : value.intValue();
	}

	/** 바뀔 때만 써서 아이템 동기화를 아낀다. */
	public static void setLook(ItemStack stack, int look) {
		if (look(stack) == look) {
			return;
		}
		if (look == PLAIN) {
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
			return HourglassSkills.slow(serverWorld, user) ? ActionResult.SUCCESS : ActionResult.FAIL;
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && entity instanceof PlayerEntity player) {
			setLook(stack, HourglassSkills.lookOf(player, stack));
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary").formatted(Formatting.GOLD, Formatting.BOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.hourglass_lore").formatted(Formatting.GOLD, Formatting.ITALIC));
		tooltip.add(Text.translatable("tooltip.fryingpan.hourglass_lore2").formatted(Formatting.GOLD, Formatting.ITALIC));
		tooltip.add(Text.translatable("tooltip.fryingpan.hourglass_crack").formatted(Formatting.DARK_AQUA));
		tooltip.add(Text.translatable("tooltip.fryingpan.hourglass_swing").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.hourglass_slow").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.hourglass_keys").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.hourglass_epoch").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary_info1").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary_info2").formatted(Formatting.GOLD));
	}
}
