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

/** 심연의 저주인형. 첫 번째 전설 무기. 왼손에 인형을 들고 오른손으로 압정을 꽂는다. */
public class HexDollItem extends Item {
	// custom_model_data 의 첫 번째 실수값 (items/hex_doll.json)
	public static final int CALM = 0;
	public static final int RESONATING = 1;
	public static final int UNLEASHED = 2;

	public HexDollItem(Settings settings) {
		super(settings);
	}

	/** 인형에 꽂힌 압정. 비트 0 눈, 1 심장, 2 다리, 3 목 */
	public static int pins(ItemStack stack) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		int mask = 0;
		for (int i = 0; data != null && i < 4; i++) {
			if (Boolean.TRUE.equals(data.getFlag(i))) {
				mask |= 1 << i;
			}
		}
		return mask;
	}

	public static int mood(ItemStack stack) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		Float value = data == null ? null : data.getFloat(0);
		return value == null ? CALM : value.intValue();
	}

	/** 바뀔 때만 써서 아이템 동기화를 아낀다. */
	public static void setLook(ItemStack stack, int pins, int mood) {
		if (pins(stack) == pins && mood(stack) == mood) {
			return;
		}
		if (pins == 0 && mood == CALM) {
			stack.remove(DataComponentTypes.CUSTOM_MODEL_DATA);
		} else {
			stack.set(DataComponentTypes.CUSTOM_MODEL_DATA, new CustomModelDataComponent(List.of((float) mood),
					List.of((pins & 1) != 0, (pins & 2) != 0, (pins & 4) != 0, (pins & 8) != 0), List.of(),
					List.of()));
		}
	}

	@Override
	public Text getName(ItemStack stack) {
		return super.getName(stack).copy().formatted(Formatting.GOLD);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld && !HexSkills.resonate(user)) {
			return ActionResult.FAIL;
		}
		return ActionResult.CONSUME;
	}

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && entity instanceof PlayerEntity player) {
			HexSkills.look(player, stack);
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
			tooltip.add(Text.translatable("tooltip.fryingpan.hex_lore" + i)
					.formatted(Formatting.DARK_PURPLE, Formatting.ITALIC));
		}
		tooltip.add(Text.translatable("tooltip.fryingpan.hex_bind").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.hex_strike").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.hex_resonance").formatted(Formatting.YELLOW));
		for (int i = 0; i < HexSkills.SKILLS; i++) {
			tooltip.add(Text.translatable("tooltip.fryingpan.hex_skill_" + HexSkills.NAMES[i],
					Text.keybind("key.fryingpan.hex_" + HexSkills.NAMES[i]))
					.formatted(i == HexSkills.FINISH ? Formatting.DARK_RED : Formatting.RED));
		}
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary_info1").formatted(Formatting.GOLD));
		tooltip.add(Text.translatable("tooltip.fryingpan.legendary_info2").formatted(Formatting.GOLD));
	}
}
