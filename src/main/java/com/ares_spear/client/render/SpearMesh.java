package com.ares_spear.client.render;

import com.ares_spear.AresSpearMod;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * The Spear of Ares as a smooth mesh (1024px atlas + emissive map) and its war banner,
 * a cloth grid rebuilt every frame so it waves. The wave formula matches tools/gen_mesh.py.
 */
public final class SpearMesh {
    public static final Identifier TEXTURE = AresSpearMod.id("textures/entity/spear_of_ares.png");
    public static final Identifier GLOW = AresSpearMod.id("textures/entity/spear_of_ares_glow.png");
    public static final Identifier ALTAR_TEXTURE = AresSpearMod.id("textures/entity/ares_altar.png");
    public static final Identifier ALTAR_GLOW = AresSpearMod.id("textures/entity/ares_altar_glow.png");

    public static AresMesh spear = AresMesh.empty();
    public static AresMesh altar = AresMesh.empty();

    // banner (model pixels), must match gen_mesh.py
    private static final float SHAFT_R = 0.36f;
    private static final float BANNER_TOP = 14.3f;
    private static final float BANNER_X0 = 8.0f + SHAFT_R + 0.02f;
    private static final float BANNER_W = 9.5f;
    private static final float BANNER_H = 5.3f;
    private static final int NU = 30, NV = 14;
    private static final float U0 = 512f / 1024f, V0 = 0f, U1 = 1f, V1 = 512f / 1024f;

    private static final float[] P = new float[(NU + 1) * (NV + 1) * 3];
    private static final float[] N = new float[(NU + 1) * (NV + 1) * 3];

    private SpearMesh() {}

    public static void reload(ResourceManager manager) {
        spear = AresMesh.load(manager, AresSpearMod.id("meshes/spear.bin"));
        altar = AresMesh.load(manager, AresSpearMod.id("meshes/altar.bin"));
    }

    /**
     * Draws the spear. The matrix stack must be in item model space (origin at the model's corner,
     * 1 unit = 1 block) - exactly what an item renderer / block entity renderer receives.
     *
     * @param time  seconds, drives the banner
     * @param wind  1 = calm wave, higher = the banner streams harder
     * @param glow  0..1 emissive strength of the runes
     */
    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay,
                              float time, float wind, float glow) {
        matrices.push();
        matrices.scale(1f / 16f, 1f / 16f, 1f / 16f);
        spear.render(matrices, consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE)), light, overlay, 1f, 1f, 1f, 1f);
        if (glow > 0.01f) {
            spear.render(matrices, consumers.getBuffer(RenderLayer.getEyes(GLOW)), LightmapTextureManager.MAX_LIGHT_COORDINATE,
                    overlay, glow, glow, glow, 1f);
        }
        renderBanner(matrices, consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE)), light, overlay, time, wind);
        if (glow > 0.01f) {
            renderBanner(matrices, consumers.getBuffer(RenderLayer.getEyes(GLOW)), LightmapTextureManager.MAX_LIGHT_COORDINATE,
                    overlay, time, wind, glow);
        }
        matrices.pop();
    }

    private static void buildBanner(float time, float wind) {
        float ampMul = 1.0f + Math.max(0f, wind - 1f) * 0.6f;
        float speed = 0.85f * (0.8f + 0.4f * wind);
        for (int i = 0; i <= NU; i++) {
            float s = i / (float) NU;
            float amp = 1.55f * (float) Math.pow(s, 1.3) * ampMul;
            float ph = (float) (2 * Math.PI * (1.3f * s - speed * time));
            for (int j = 0; j <= NV; j++) {
                float t = j / (float) NV;
                float w = MathHelper.sin(ph) * 0.75f
                        + 0.25f * MathHelper.sin((float) (2 * Math.PI * (2.6f * s + 0.35f * t - 1.6f * time)) + 0.4f);
                float x = BANNER_X0 + BANNER_W * s * (1 - 0.05f * s) - 0.18f * amp * Math.abs(MathHelper.cos(ph));
                float y = BANNER_TOP - BANNER_H * t * (1 - 0.12f * s) - 0.85f * s * s / wind + 0.22f * amp * MathHelper.sin(ph + 1.1f);
                float z = 8.0f + amp * w;
                int k = (i * (NV + 1) + j) * 3;
                P[k] = x;
                P[k + 1] = y;
                P[k + 2] = z;
            }
        }
        for (int i = 0; i <= NU; i++) {
            for (int j = 0; j <= NV; j++) {
                int a = (Math.min(i + 1, NU) * (NV + 1) + j) * 3, b = (Math.max(i - 1, 0) * (NV + 1) + j) * 3;
                int c = (i * (NV + 1) + Math.min(j + 1, NV)) * 3, d = (i * (NV + 1) + Math.max(j - 1, 0)) * 3;
                float dux = P[a] - P[b], duy = P[a + 1] - P[b + 1], duz = P[a + 2] - P[b + 2];
                float dvx = P[c] - P[d], dvy = P[c + 1] - P[d + 1], dvz = P[c + 2] - P[d + 2];
                // n = dv x du
                float nx = dvy * duz - dvz * duy;
                float ny = dvz * dux - dvx * duz;
                float nz = dvx * duy - dvy * dux;
                float len = MathHelper.sqrt(nx * nx + ny * ny + nz * nz) + 1e-6f;
                int k = (i * (NV + 1) + j) * 3;
                N[k] = nx / len;
                N[k + 1] = ny / len;
                N[k + 2] = nz / len;
            }
        }
    }

    private static void renderBanner(MatrixStack matrices, VertexConsumer vc, int light, int overlay, float time, float wind) {
        buildBanner(time, wind);
        emitBanner(matrices, vc, light, overlay, 1f);
    }

    private static void renderBanner(MatrixStack matrices, VertexConsumer vc, int light, int overlay, float time, float wind, float glow) {
        // geometry is already built by the colour pass of this frame
        emitBanner(matrices, vc, light, overlay, glow);
    }

    private static void emitBanner(MatrixStack matrices, VertexConsumer vc, int light, int overlay, float c) {
        MatrixStack.Entry e = matrices.peek();
        Matrix4f pm = e.getPositionMatrix();
        Matrix3f nm = e.getNormalMatrix();
        final float off = 0.025f;
        for (int side = 0; side < 2; side++) {
            float sg = side == 0 ? 1f : -1f;
            for (int i = 0; i < NU; i++) {
                for (int j = 0; j < NV; j++) {
                    int[][] corners = side == 0
                            ? new int[][]{{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}}
                            : new int[][]{{i, j + 1}, {i + 1, j + 1}, {i + 1, j}, {i, j}};
                    for (int[] cr : corners) {
                        int k = (cr[0] * (NV + 1) + cr[1]) * 3;
                        float u = U0 + (U1 - U0) * cr[0] / NU;
                        float v = V0 + (V1 - V0) * cr[1] / NV;
                        vc.vertex(pm, P[k] + N[k] * off * sg, P[k + 1] + N[k + 1] * off * sg, P[k + 2] + N[k + 2] * off * sg)
                                .color(c, c, c, 1f)
                                .texture(u, v)
                                .overlay(overlay)
                                .light(light)
                                .normal(nm, N[k] * sg, N[k + 1] * sg, N[k + 2] * sg)
                                .next();
                    }
                }
            }
        }
    }

    /** The altar, in block space (origin at the block corner). */
    public static void renderAltar(MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay, float glow) {
        matrices.push();
        matrices.scale(1f / 16f, 1f / 16f, 1f / 16f);
        altar.render(matrices, consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(ALTAR_TEXTURE)), light, overlay, 1f, 1f, 1f, 1f);
        if (glow > 0.01f) {
            altar.render(matrices, consumers.getBuffer(RenderLayer.getEyes(ALTAR_GLOW)), LightmapTextureManager.MAX_LIGHT_COORDINATE,
                    overlay, glow, glow, glow, 1f);
        }
        matrices.pop();
    }
}
