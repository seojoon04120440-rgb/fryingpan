package com.ares_spear.client.render;

import com.ares_spear.AresSpearMod;
import com.ares_spear.client.ClientHeirState;
import net.fabricmc.fabric.api.client.model.BakedModelManagerHelper;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * Item renderer for the spear (the item model is builtin/entity).
 * GUI, dropped item and item frame show the painted icon; hands (first and third person)
 * get the smooth 3D spear with its waving banner and glowing runes.
 */
public class SpearItemRenderer implements BuiltinItemRendererRegistry.DynamicItemRenderer {
    public static final Identifier ICON_MODEL = AresSpearMod.id("item/spear_of_ares_icon");

    @Override
    public void render(ItemStack stack, ModelTransformationMode mode, MatrixStack matrices,
                       VertexConsumerProvider consumers, int light, int overlay) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mode == ModelTransformationMode.GUI || mode == ModelTransformationMode.GROUND || mode == ModelTransformationMode.FIXED) {
            BakedModel icon = BakedModelManagerHelper.getModel(mc.getBakedModelManager(), ICON_MODEL);
            if (icon != null) {
                matrices.push();
                matrices.translate(0.5f, 0.5f, 0.5f); // undo the builtin model's centering, the icon model does its own
                mc.getItemRenderer().renderItem(stack, mode, false, matrices, consumers, light, overlay, icon);
                matrices.pop();
            }
            return;
        }
        float time = time(mc);
        float wind = 1.0f;
        boolean firstPerson = mode == ModelTransformationMode.FIRST_PERSON_RIGHT_HAND || mode == ModelTransformationMode.FIRST_PERSON_LEFT_HAND;
        if (firstPerson && mc.player != null) {
            double speed = mc.player.getVelocity().horizontalLength();
            wind = 1.0f + (float) MathHelper.clamp(speed * 4.0, 0.0, 1.6);
        } else if (mode != ModelTransformationMode.NONE) {
            wind = 1.25f;
        }
        float glow = 0.55f + 0.45f * ClientHeirState.stageGlow(time);
        SpearMesh.render(matrices, consumers, light, overlay, time, wind, glow);
    }

    public static float time(MinecraftClient mc) {
        if (mc.world == null) return (System.currentTimeMillis() % 1_000_000L) / 1000f;
        return ((mc.world.getTime() % 24000L) + mc.getTickDelta()) / 20f;
    }
}
