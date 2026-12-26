package kr.hwando.item;

import kr.hwando.combat.HwandoConfig;
import net.minecraft.item.ToolMaterial;
import net.minecraft.recipe.Ingredient;

/** 환도의 쇠. 내구도 0 = 닳지 않음. */
public enum DarkSteelMaterial implements ToolMaterial {
	INSTANCE;

	@Override
	public int getDurability() {
		return 0;
	}

	@Override
	public float getMiningSpeedMultiplier() {
		return 8.0F;
	}

	@Override
	public float getAttackDamage() {
		return HwandoConfig.MATERIAL_DAMAGE;
	}

	@Override
	public int getMiningLevel() {
		return 3;
	}

	@Override
	public int getEnchantability() {
		return 14;
	}

	@Override
	public Ingredient getRepairIngredient() {
		// 닳지 않으니 고칠 일도 없다.
		return Ingredient.EMPTY;
	}
}
