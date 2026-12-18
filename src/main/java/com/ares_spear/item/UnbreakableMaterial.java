package com.ares_spear.item;

import net.minecraft.item.ToolMaterial;
import net.minecraft.recipe.Ingredient;

/**
 * A tool material that copies another one (netherite for the spear: damage, speed, enchantability,
 * repair item) but has no durability at all, so the stack is never damageable - no durability bar,
 * no Unbreaking/Mending, nothing to break.
 */
public record UnbreakableMaterial(ToolMaterial base) implements ToolMaterial {
    @Override
    public int getDurability() {
        return 0;
    }

    @Override
    public float getMiningSpeedMultiplier() {
        return base.getMiningSpeedMultiplier();
    }

    @Override
    public float getAttackDamage() {
        return base.getAttackDamage();
    }

    @Override
    public int getMiningLevel() {
        return base.getMiningLevel();
    }

    @Override
    public int getEnchantability() {
        return base.getEnchantability();
    }

    @Override
    public Ingredient getRepairIngredient() {
        return base.getRepairIngredient();
    }
}
