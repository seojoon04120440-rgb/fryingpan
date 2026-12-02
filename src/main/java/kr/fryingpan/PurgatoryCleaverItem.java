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
 * 연옥의 식칼. 좌클릭 연옥 대참격, 우클릭 강철 쳐내기, 전용 키 5개와 F 연옥의 심판.
 * 담금질 온도가 오를수록 칼날이 식은 흑요석 → 달아오른 붉은 균열 → 백열한 칼날로 바뀐다.
 */
public class PurgatoryCleaverItem extends Item {
	// custom_model_data 값 (items/purgatory_cleaver.json). COLD 는 값 없음.
	public static final int COLD = 0;
	public static final int HOT = 1;
	public static final int BLAZE = 2;

	public PurgatoryCleaverItem(Settings settings) {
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
		if (world instanceof ServerWorld serverWorld) {
			return PurgatorySkills.guard(serverWorld, user) ? ActionResult.SUCCESS : ActionResult.FAIL;
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && entity instanceof PlayerEntity player) {
			setLook(stack, PurgatorySkills.lookOf(player, stack));
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary").formatted(Formatting.GOLD, Formatting.BOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.lore_purgatory1").formatted(Formatting.RED, Formatting.ITALIC));
		tooltip.add(Text.translatable("tooltip.fryingpan.lore_purgatory2").formatted(Formatting.RED, Formatting.ITALIC));
		tooltip.add(Text.translatable("tooltip.fryingpan.purgatory_heat").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.purgatory_swing").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.purgatory_guard").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.purgatory_keys").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.purgatory_judgment").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary_info1").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary_info2").formatted(Formatting.GOLD));
	}
}
