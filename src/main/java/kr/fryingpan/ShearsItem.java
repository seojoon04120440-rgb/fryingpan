package kr.fryingpan;

import java.util.List;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** 내구도가 없는 주방 가위. 좌클릭 2연속 가위질, 우클릭 싹둑 패링, F 거대 가위 일섬. */
public class ShearsItem extends Item {
	public ShearsItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (!world.isClient && !ShearSkills.startParry(user)) {
			return ActionResult.FAIL;
		}
		return ActionResult.CONSUME;
	}

	/** 벌어진 모양인 채로 저장되었거나 복사된 가위는 다시 오므린다. */
	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && stack.contains(DataComponentTypes.CUSTOM_MODEL_DATA) && !ShearProps.isFramed(stack)) {
			stack.remove(DataComponentTypes.CUSTOM_MODEL_DATA);
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.shear_snip").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.shear_finish").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.shear_parry").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.shear_finale").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.drop.kitchen_shears").formatted(Formatting.GREEN));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
