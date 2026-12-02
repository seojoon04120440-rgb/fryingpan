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
 * 만찬의 수확자. 좌클릭 수확의 대참격, 우클릭 영혼 낫질 회수, 전용 키 5개와 F 최후의 추수.
 * 수확 스택이 쌓이면 낫이 붉게 달아오르고, 최후의 추수 때는 낫날이 눈부시게 타오른다.
 */
public class HarvestItem extends Item {
	// custom_model_data 값 (items/banquet_harvester.json). PLAIN 은 값 없음.
	public static final int PLAIN = 0;
	public static final int RIPE = 1;
	public static final int REAPING = 2;

	public HarvestItem(Settings settings) {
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
			return HarvestSkills.spin(serverWorld, user) ? ActionResult.SUCCESS : ActionResult.FAIL;
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && entity instanceof PlayerEntity player) {
			setLook(stack, HarvestSkills.lookOf(player, stack));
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
			tooltip.add(Text.translatable("tooltip.fryingpan.harvest_lore" + i).formatted(Formatting.GOLD, Formatting.ITALIC));
		}
		tooltip.add(Text.translatable("tooltip.fryingpan.harvest_stack").formatted(Formatting.DARK_RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.harvest_swing").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.harvest_spin").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.harvest_keys").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.harvest_finale").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary_info1").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary_info2").formatted(Formatting.GOLD));
	}
}
