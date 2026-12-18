package com.ares_spear.client.render;

import com.ares_spear.block.AresAltarBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;

/**
 * The ancient altar: rises out of the ground (ease-out with a little overshoot and a tremble),
 * runes pulse, and the spear stands planted in it - butt sunk in the stone, banner waving -
 * until the heir pulls it out.
 */
public class AltarRenderer implements BlockEntityRenderer<AresAltarBlockEntity> {
    /** where the spear's butt goes: altar top (13.4 px) minus how deep it is sunk */
    private static final float SPEAR_Y = 13.4f + 7.0f - 2.8f;

    public AltarRenderer(BlockEntityRendererFactory.Context ctx) {
    }

    @Override
    public void render(AresAltarBlockEntity be, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers,
                       int light, int overlay) {
        float p = be.riseProgress(tickDelta);
        float eased = 1f - (float) Math.pow(1f - p, 3);
        float overshoot = p < 1f ? MathHelper.sin(p * (float) Math.PI) * 0.06f : 0f;
        float drop = (1f - eased) * 1.0f;
        float time = SpearItemRenderer.time(MinecraftClient.getInstance());
        float tremble = p < 1f ? (MathHelper.sin(time * 90f) * 0.012f) : 0f;

        matrices.push();
        matrices.translate(tremble, -drop + overshoot, -tremble * 0.6f);
        float glow = 0.6f + 0.4f * MathHelper.sin(time * 2.4f);
        if (!be.hasSpear()) glow *= 0.35f;
        SpearMesh.renderAltar(matrices, consumers, light, overlay, glow);
        if (be.hasSpear()) {
            matrices.push();
            matrices.translate(0f, SPEAR_Y / 16f, 0f);
            float sway = MathHelper.sin(time * 1.3f) * 0.6f;
            matrices.translate(0.5f, 0f, 0.5f);
            matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(be.getPos().hashCode() % 360));
            matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Z.rotationDegrees(sway * 0.15f));
            matrices.translate(-0.5f, 0f, -0.5f);
            SpearMesh.render(matrices, consumers, light, overlay, time + be.getPos().getX() * 0.37f, 1.6f,
                    0.7f + 0.3f * MathHelper.sin(time * 3.1f));
            matrices.pop();
        }
        matrices.pop();
    }

    @Override
    public boolean rendersOutsideBoundingBox(AresAltarBlockEntity be) {
        return true;
    }

    @Override
    public int getRenderDistance() {
        return 96;
    }
}
