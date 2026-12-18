package com.ares_spear.item;

import com.ares_spear.ritual.SuccessionRitual;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Mark of War. Right click to begin the three-stage Succession Ritual:
 * 1. Omen - a rune circle opens on the ground, monsters are thrown back, a crimson rift gathers.
 * 2. Descent - crimson lightning strikes, the ancient altar rises with the spear planted in it.
 * 3. Succession - the heir pulls the spear out (right click the altar) and swears the oath.
 */
public class MarkOfWarItem extends Item {
    public MarkOfWarItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient) return TypedActionResult.consume(stack);
        if (user instanceof ServerPlayerEntity sp && SuccessionRitual.tryStart(sp)) {
            if (!sp.getAbilities().creativeMode) stack.decrement(1);
            sp.getItemCooldownManager().set(this, 100);
            return TypedActionResult.consume(stack);
        }
        return TypedActionResult.fail(stack);
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return true;
    }

    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.translatable("tooltip.ares_spear.mark.lore").formatted(Formatting.DARK_RED, Formatting.ITALIC));
        tooltip.add(Text.translatable("tooltip.ares_spear.mark.use").formatted(Formatting.GRAY));
    }
}
