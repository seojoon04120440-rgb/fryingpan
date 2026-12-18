package com.ares_spear.client;

import com.ares_spear.ModItems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

/** Client half of the spear tooltip: the holder's live bloodlust (installed by AresSpearClient). */
public final class ClientTooltip {
    private ClientTooltip() {}

    public static void append(ItemStack stack, List<Text> tooltip, TooltipContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || !stack.isOf(ModItems.SPEAR_OF_ARES)) return;
        tooltip.add(Text.empty());
        tooltip.add(Text.translatable("tooltip.ares_spear.spear.state",
                        Text.translatable("hud.ares_spear.stage." + ClientHeirState.stage),
                        (int) ClientHeirState.rage)
                .formatted(ClientHeirState.stage >= 3 ? Formatting.RED : Formatting.DARK_RED));
        if (ClientHeirState.combo >= 2) {
            tooltip.add(Text.translatable("tooltip.ares_spear.spear.combo", ClientHeirState.combo).formatted(Formatting.GOLD));
        }
    }
}
