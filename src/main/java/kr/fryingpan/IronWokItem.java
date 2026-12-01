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

/** 무쇠 웍. 좌클릭 퍼 올리기 강타, 우클릭 튕겨내기, F 화염 볶음 폭발. (화구 캐논과는 다른 무기) */
public class IronWokItem extends Item {
	// custom_model_data 값 (items/cast_iron_wok.json). COLD 는 값 없음.
	public static final int COLD = 0;
	public static final int HOT = 1;     // 달아오른 무쇠
	public static final int GUARD = 2;   // 오목한 면을 앞으로 세움
	public static final int BLAZE = 3;   // 불길이 치솟는 웍

	public IronWokItem(Settings settings) {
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
		if (world instanceof ServerWorld && !IronWokSkills.parry(user)) {
			return ActionResult.FAIL;
		}
		return ActionResult.CONSUME;
	}

	/** 상태에 맞는 모양을 유지한다. (서버가 갑자기 꺼져 남은 모양도 되돌린다) */
	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (!world.isClient && entity instanceof PlayerEntity player) {
			setLook(stack, IronWokSkills.lookOf(player, stack));
		}
	}

	@Override
	public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
		return false;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.fryingpan.iron_wok_heat").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.fryingpan.iron_wok_scoop").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.fryingpan.iron_wok_parry").formatted(Formatting.YELLOW));
		tooltip.add(Text.translatable("tooltip.fryingpan.iron_wok_blast").formatted(Formatting.LIGHT_PURPLE));
		tooltip.add(Text.translatable("tooltip.fryingpan.unbreakable").formatted(Formatting.AQUA));
	}
}
