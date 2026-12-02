package kr.fryingpan;

import net.minecraft.item.ItemStack;

public final class KitchenWeapons {
	/** 왼손 금지, F 특수공격, 전용 모션이 적용되는 무기인지 */
	public static boolean isWeapon(ItemStack stack) {
		return stack.isOf(FryingPanMod.FRYING_PAN) || stack.isOf(FryingPanMod.ROLLING_PIN)
				|| stack.isOf(FryingPanMod.CULINARY_TORCH) || stack.isOf(FryingPanMod.HAND_MIXER)
				|| stack.isOf(FryingPanMod.KITCHEN_TONGS) || stack.isOf(FryingPanMod.RUBBER_GLOVES)
				|| stack.isOf(FryingPanMod.CHINESE_CLEAVER) || stack.isOf(FryingPanMod.INDUCTION)
				|| stack.isOf(FryingPanMod.SAUCE_BOTTLES)
				|| stack.isOf(FryingPanMod.MEAT_TENDERIZER) || stack.isOf(FryingPanMod.TOASTER_LAUNCHER)
				|| stack.isOf(FryingPanMod.KITCHEN_SHEARS) || stack.isOf(FryingPanMod.MICROWAVE_CANNON)
				|| stack.isOf(FryingPanMod.CHEESE_GRATER) || stack.isOf(FryingPanMod.MEAT_HOOK)
				|| stack.isOf(FryingPanMod.PIZZA_CUTTER) || stack.isOf(FryingPanMod.KNIFE_BLOCK)
				|| stack.isOf(FryingPanMod.WOK_BURNER)
				|| stack.isOf(FryingPanMod.PIZZA_WHEEL)
				|| stack.isOf(FryingPanMod.CAST_IRON_WOK)
				|| stack.isOf(FryingPanMod.REFRIGERATOR)
				|| stack.isOf(FryingPanMod.ELECTRIC_CHAINSAW)
				|| stack.isOf(FryingPanMod.PRESSURE_COOKER)
				|| stack.isOf(FryingPanMod.BONE_LADLE)
				|| stack.isOf(FryingPanMod.WAFFLE_IRON)
				|| stack.isOf(FryingPanMod.NOODLE_MAKER)
				|| stack.isOf(FryingPanMod.FRY_BASKET)
				|| stack.isOf(FryingPanMod.CHEF_CARVER)
				|| stack.isOf(FryingPanMod.ROTISSERIE_SKEWER)
				|| stack.isOf(FryingPanMod.BREAD_KNIFE)
				|| stack.isOf(FryingPanMod.ESPRESSO_MACHINE)
				|| stack.isOf(FryingPanMod.PURGATORY_CLEAVER)
				|| stack.isOf(FryingPanMod.GLUTTONY_SILVERWARE)
				|| stack.isOf(FryingPanMod.HOURGLASS_RUIN)
				|| stack.isOf(FryingPanMod.BANQUET_HARVESTER)
				|| stack.isOf(FryingPanMod.TWIN_CARVERS)
				|| stack.isOf(FryingPanMod.REVOLVING_SCYTHE)
				|| stack.isOf(FryingPanMod.ECLIPSE_CLEAVER)
				|| stack.isOf(FryingPanMod.HEX_DOLL);
	}

	private KitchenWeapons() {
	}
}
