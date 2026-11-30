package kr.fryingpan;

import java.util.List;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.ItemStack;

/** 아이템 모델을 바꾸는 표시 (믹서: 거품기가 도는 중, 집게: 오므린 상태) */
public final class ModelFlag {
	private ModelFlag() {
	}

	public static boolean isSet(ItemStack stack) {
		CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
		return data != null && Boolean.TRUE.equals(data.getFlag(0));
	}

	public static void set(ItemStack stack, boolean on) {
		if (on) {
			stack.set(DataComponentTypes.CUSTOM_MODEL_DATA,
					new CustomModelDataComponent(List.of(), List.of(true), List.of(), List.of()));
		} else {
			stack.remove(DataComponentTypes.CUSTOM_MODEL_DATA);
		}
	}
}
