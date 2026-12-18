package com.ares_spear.item;

import com.ares_spear.HeirState;
import com.ares_spear.combat.AresCombatHandler;
import net.minecraft.block.BlockState;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolMaterial;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Spear of Ares. A netherite-tier {@link SwordItem} that never loses durability.
 *
 * Controls
 *   left click            Extended Thrust (6.5 block line, pierces, breaks shield guards)
 *   right click hold      charge, release = Meteor Slam   (or V)
 *   sneak + right click   War's Roar                       (or G)
 *
 * Rendering is a smooth 3D mesh with a waving war banner (client: SpearItemRenderer).
 */
public class SpearOfAresItem extends SwordItem {
    /**
     * Client-only tooltip extension, installed by the client entrypoint. The item class never
     * touches client classes itself, so it is safe on a dedicated server.
     */
    public interface TooltipHook {
        void append(ItemStack stack, List<Text> tooltip, TooltipContext context);
    }

    public static TooltipHook clientTooltip = null;

    public SpearOfAresItem(ToolMaterial material, int attackDamage, float attackSpeed, Settings settings) {
        super(material, attackDamage, attackSpeed, settings);
    }

    // ------------------------------------------------------------------ no durability, ever
    @Override
    public boolean isDamageable() {
        return false;
    }

    @Override
    public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return true;
    }

    @Override
    public boolean postMine(ItemStack stack, World world, BlockState state, BlockPos pos, LivingEntity miner) {
        return true;
    }

    @Override
    public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        if (!world.isClient && stack.getDamage() > 0) stack.setDamage(0);
    }

    // ------------------------------------------------------------------ charge / roar
    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.SPEAR;
    }

    @Override
    public int getMaxUseTime(ItemStack stack) {
        return 72000;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (hand != Hand.MAIN_HAND) return TypedActionResult.pass(stack);
        if (user.isSneaking()) {
            if (!world.isClient && user instanceof ServerPlayerEntity sp) AresCombatHandler.tryRoar(sp);
            return TypedActionResult.consume(stack);
        }
        user.setCurrentHand(hand);
        return TypedActionResult.consume(stack);
    }

    @Override
    public void onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
        int charged = getMaxUseTime(stack) - remainingUseTicks;
        if (!world.isClient && user instanceof ServerPlayerEntity sp && charged >= HeirState.SLAM_MIN_CHARGE) {
            AresCombatHandler.tryStartSlam(sp, Math.min(1.0f, charged / 30.0f));
        }
    }

    // ------------------------------------------------------------------ tooltip
    @Override
    public void appendTooltip(ItemStack stack, @Nullable World world, List<Text> tooltip, TooltipContext context) {
        tooltip.add(Text.translatable("tooltip.ares_spear.spear.lore").formatted(Formatting.DARK_RED, Formatting.ITALIC));
        tooltip.add(Text.empty());
        tooltip.add(Text.translatable("tooltip.ares_spear.spear.thrust").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.ares_spear.spear.slam").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.ares_spear.spear.roar").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.ares_spear.spear.bloodlust").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.ares_spear.spear.unbreakable").formatted(Formatting.GOLD));
        if (world != null && world.isClient && clientTooltip != null) {
            clientTooltip.append(stack, tooltip, context);
        }
        super.appendTooltip(stack, world, tooltip, context);
    }
}
