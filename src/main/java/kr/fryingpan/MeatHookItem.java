package kr.fryingpan;

import java.util.List;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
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

/** 내구도가 없는 사슬 고기 갈고리. 좌클릭 채찍, 우클릭 와이어 그랩, F 낚아채기. */
public class MeatHookItem extends Item {
	// 월드에 그리는 부품의 custom_model_data 값 (items/meat_hook.json)
	public static final int LINK = 1;
	public static final int HEAD = 2;
	public static final int RED_LINK = 3;
	public static final int RED_HEAD = 4;

	public MeatHookItem(Settings settings) {
		super(settings);
	}

	public static ItemStack shape(int model) {
		ItemStack stack = new ItemStack(FryingPanMod.MEAT_HOOK);
		stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
				new CustomModelDataComponent(List.of((float) model), List.of(), List.of(), List.of()));
		return stack;
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (hand != Hand.MAIN_HAND || TongsSkills.isHeld(user)) {
			return ActionResult.PASS;
		}
		if (world instanceof ServerWorld && !MeatHookSkills.throwHook(user)) {
			return ActionResult.FAIL;
		}
		return ActionResult.CONSUME;
	}

	/** 서버가 갑자기 꺼져 "갈고리가 나가 있는 모양"으로 남은 아이템을 되돌린다. */
	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && ModelFlag.isSet(stack)
				&& entity instanceof PlayerEntity player && !MeatHookSkills.isOut(player, stack)
				&& !MeatHookFinale.isActive(player)) {
			ModelFlag.set(stack, false);
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.hook_mark").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.hook_whip").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.hook_wire").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.hook_finale").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
