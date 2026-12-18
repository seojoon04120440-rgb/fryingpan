package com.ares_spear.client;

import com.ares_spear.HeirState;
import com.ares_spear.ModItems;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/**
 * HUD of the heir:
 *  - bottom centre: bloodlust gauge with stage marks, stage name and value
 *  - next to it: three cooldown tiles (thrust / slam / roar) with their keys
 *  - around the crosshair: a red ring that fills while charging the slam (gold when ready)
 *  - right of the crosshair: kill combo badge
 *  - pop texts (EXECUTION / GUARD BREAK), stage-3 vignette and flashes for ascension / claim / ritual
 */
public final class ClientHeirHud {
    private static final int W = 132;

    private ClientHeirHud() {}

    public static void render(DrawContext ctx, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;
        boolean holding = mc.player.getMainHandStack().isOf(ModItems.SPEAR_OF_ARES);
        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();
        float time = (mc.world == null ? 0 : (mc.world.getTime() % 100000L)) + tickDelta;

        overlays(ctx, sw, sh, time);
        if (!holding && ClientHeirState.shownRage < 0.5f) return;

        TextRenderer tr = mc.textRenderer;
        int stage = ClientHeirState.stage;
        float rage = ClientHeirState.shownRage;

        // --- bloodlust gauge
        int x0 = sw / 2 - W / 2;
        int y0 = sh - 60 - (mc.player.isCreative() ? -14 : 0);
        ctx.fill(x0 - 2, y0 - 2, x0 + W + 2, y0 + 7, 0xC0100306);
        ctx.fill(x0 - 1, y0 - 1, x0 + W + 1, y0 + 6, 0xFF3A0A0E);
        int fill = (int) (W * MathHelper.clamp(rage / 100f, 0f, 1f));
        int c1 = stage >= 3 ? 0xFFFF3A1E : stage == 2 ? 0xFFD0161E : 0xFF8E0D14;
        int c2 = stage >= 3 ? 0xFFFFC060 : stage == 2 ? 0xFFFF5A30 : 0xFFC41A22;
        if (fill > 0) {
            ctx.fillGradient(x0, y0, x0 + fill, y0 + 5, c2, c1);
            if (stage >= 2) {
                // moving shine
                int sx = x0 + (int) ((time * 3) % (W + 20)) - 10;
                int a = Math.max(x0, sx), b = Math.min(x0 + fill, sx + 8);
                if (b > a) ctx.fill(a, y0, b, y0 + 5, 0x55FFFFFF);
            }
        }
        // stage marks at 40 and 80
        for (int m : new int[]{40, 80}) {
            int mx = x0 + W * m / 100;
            ctx.fill(mx, y0 - 1, mx + 1, y0 + 6, 0xFFFFD27A);
        }
        Text label = Text.translatable("hud.ares_spear.stage." + stage);
        int labelColor = stage >= 3 ? pulse(0xFFFF4A2A, 0xFFFFD080, time * 0.25f) : stage == 2 ? 0xFFFF5A3A : 0xFFC9A0A0;
        ctx.drawTextWithShadow(tr, label, x0, y0 - 11, labelColor);
        String val = String.valueOf((int) rage);
        ctx.drawTextWithShadow(tr, val, x0 + W - tr.getWidth(val), y0 - 11, 0xFFFFE0C0);

        // --- cooldown tiles
        int tx = x0 + W + 6;
        tile(ctx, tr, tx, y0 - 10, AresSpearClient.thrustKey, Math.max(ClientHeirState.localThrustCd, ClientHeirState.thrustCd),
                HeirState.THRUST_COOLDOWN, 0xFFE03A2A);
        tile(ctx, tr, tx + 18, y0 - 10, AresSpearClient.slamKey, ClientHeirState.slamCd, HeirState.SLAM_COOLDOWN, 0xFFFF8A2A);
        tile(ctx, tr, tx + 36, y0 - 10, AresSpearClient.roarKey, ClientHeirState.roarCd, HeirState.ROAR_COOLDOWN, 0xFFB01020);

        // --- charge ring around the crosshair
        if (mc.player.isUsingItem() && mc.player.getActiveItem().isOf(ModItems.SPEAR_OF_ARES)) {
            float p = MathHelper.clamp((mc.player.getItemUseTime() + tickDelta) / (float) HeirState.SLAM_MIN_CHARGE, 0f, 1f);
            float full = MathHelper.clamp((mc.player.getItemUseTime() + tickDelta) / 30f, 0f, 1f);
            boolean ready = p >= 1f && ClientHeirState.slamCd <= 0;
            int col = ready ? pulse(0xFFFFC14A, 0xFFFFF0C0, time * 0.4f) : 0xFFE0242A;
            ring(ctx, sw / 2f, sh / 2f, 11f, 13f, 0f, 1f, 0x60200000);
            ring(ctx, sw / 2f, sh / 2f, 11f, 13f, 0f, p, col);
            if (ready) ring(ctx, sw / 2f, sh / 2f, 15f, 16.2f, 0f, full, 0xFFFF6A2A);
        }

        // --- kill combo badge
        if (ClientHeirState.combo >= 2 && ClientHeirState.comboTimer > 0) {
            float pop = 1f + ClientHeirState.comboPop / 10f * 0.6f;
            String n = "x" + ClientHeirState.combo;
            var ms = ctx.getMatrices();
            ms.push();
            ms.translate(sw / 2f + 26, sh / 2f - 10, 0);
            ms.scale(1.6f * pop, 1.6f * pop, 1f);
            ctx.drawTextWithShadow(tr, n, 0, 0, pulse(0xFFFF3A2A, 0xFFFFD27A, time * 0.3f));
            ms.pop();
            ctx.drawTextWithShadow(tr, Text.translatable("hud.ares_spear.combo"), (int) (sw / 2f + 26), (int) (sh / 2f + 5), 0xFFE0B0A0);
            int bw = (int) (40 * ClientHeirState.comboTimer / 120f);
            ctx.fill((int) (sw / 2f + 26), (int) (sh / 2f + 15), (int) (sw / 2f + 26) + bw, (int) (sh / 2f + 16), 0xFFFF4A2A);
        }

        // --- pop texts
        if (ClientHeirState.executionPop > 0) {
            popText(ctx, tr, Text.translatable("hud.ares_spear.execution"), sw / 2, sh / 2 - 34, ClientHeirState.executionPop, 22, 0xFFFF2A1A);
        } else if (ClientHeirState.guardBreakPop > 0) {
            popText(ctx, tr, Text.translatable("hud.ares_spear.guard_break"), sw / 2, sh / 2 - 34, ClientHeirState.guardBreakPop, 24, 0xFFFFC04A);
        }
        if (ClientHeirState.ascensionFlash > 0) {
            popText(ctx, tr, Text.translatable("hud.ares_spear.ascension"), sw / 2, sh / 2 - 60, ClientHeirState.ascensionFlash, 30, 0xFFFF5A2A);
        }
    }

    private static void overlays(DrawContext ctx, int sw, int sh, float time) {
        // stage 3: pulsing crimson vignette
        if (ClientHeirState.stage >= 3) {
            float a = 0.16f + 0.08f * MathHelper.sin(time * 0.25f);
            vignette(ctx, sw, sh, a);
        }
        int flash = Math.max(ClientHeirState.ascensionFlash * 6 / 3, Math.max(ClientHeirState.claimFlash * 5, ClientHeirState.ritualFlash * 4));
        if (ClientHeirState.slamFlash > 0) flash = Math.max(flash, ClientHeirState.slamFlash * 9);
        if (flash > 0) {
            int alpha = MathHelper.clamp(flash, 0, 140);
            ctx.fill(0, 0, sw, sh, (alpha << 24) | 0x6A0008);
        }
    }

    private static void vignette(DrawContext ctx, int sw, int sh, float alpha) {
        int a = (int) (alpha * 255) << 24;
        int band = Math.max(20, sh / 5);
        ctx.fillGradient(0, 0, sw, band, a | 0x800010, 0x00800010);
        ctx.fillGradient(0, sh - band, sw, sh, 0x00800010, a | 0x800010);
        Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferBuilder buf = Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        float r = 0.5f, g = 0f, b = 0.06f;
        // left
        buf.vertex(m, 0, 0, 0).color(r, g, b, alpha).next();
        buf.vertex(m, 0, sh, 0).color(r, g, b, alpha).next();
        buf.vertex(m, band, sh, 0).color(r, g, b, 0f).next();
        buf.vertex(m, band, 0, 0).color(r, g, b, 0f).next();
        // right
        buf.vertex(m, sw - band, 0, 0).color(r, g, b, 0f).next();
        buf.vertex(m, sw - band, sh, 0).color(r, g, b, 0f).next();
        buf.vertex(m, sw, sh, 0).color(r, g, b, alpha).next();
        buf.vertex(m, sw, 0, 0).color(r, g, b, alpha).next();
        Tessellator.getInstance().draw();
        RenderSystem.disableBlend();
    }

    private static void tile(DrawContext ctx, TextRenderer tr, int x, int y, KeyBinding key, int cd, int max, int color) {
        ctx.fill(x, y, x + 16, y + 16, 0xC0100306);
        ctx.fill(x + 1, y + 1, x + 15, y + 15, cd > 0 ? 0xFF2A1012 : 0xFF4A1418);
        if (cd > 0) {
            int h = (int) (14 * MathHelper.clamp(cd / (float) max, 0f, 1f));
            ctx.fill(x + 1, y + 15 - h, x + 15, y + 15, 0xA0000000);
        } else {
            ctx.fill(x + 1, y + 14, x + 15, y + 15, color);
        }
        String k = key == null ? "?" : key.getBoundKeyLocalizedText().getString();
        if (k.length() > 2) k = k.substring(0, 2);
        ctx.drawCenteredTextWithShadow(tr, k, x + 8, y + 4, cd > 0 ? 0xFF8A7070 : 0xFFFFE6D0);
    }

    private static void popText(DrawContext ctx, TextRenderer tr, Text text, int cx, int cy, int left, int total, int color) {
        float t = 1f - left / (float) total;
        float scale = 2.2f - 0.6f * Math.min(1f, t * 4f);
        int alpha = (int) (255 * MathHelper.clamp(left / 6f, 0f, 1f));
        var ms = ctx.getMatrices();
        ms.push();
        ms.translate(cx, cy, 0);
        ms.scale(scale, scale, 1f);
        int w = tr.getWidth(text);
        ctx.drawTextWithShadow(tr, text, -w / 2, -4, (alpha << 24) | (color & 0xFFFFFF));
        ms.pop();
    }

    /** Partial ring (thick arc) from fraction a to b, clockwise from the top. */
    private static void ring(DrawContext ctx, float cx, float cy, float r0, float r1, float a, float b, int argb) {
        if (b <= a) return;
        Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
        float ca = ((argb >>> 24) & 255) / 255f, cr = ((argb >> 16) & 255) / 255f, cg = ((argb >> 8) & 255) / 255f, cb = (argb & 255) / 255f;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferBuilder buf = Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
        int segs = Math.max(2, (int) (48 * (b - a)));
        for (int i = 0; i <= segs; i++) {
            float f = a + (b - a) * i / segs;
            double ang = f * Math.PI * 2 - Math.PI / 2;
            float c = (float) Math.cos(ang), s = (float) Math.sin(ang);
            buf.vertex(m, cx + c * r1, cy + s * r1, 0).color(cr, cg, cb, ca).next();
            buf.vertex(m, cx + c * r0, cy + s * r0, 0).color(cr, cg, cb, ca).next();
        }
        Tessellator.getInstance().draw();
        RenderSystem.disableBlend();
    }

    private static int pulse(int a, int b, float t) {
        float k = 0.5f + 0.5f * MathHelper.sin(t);
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        int r = (int) (ar + (br - ar) * k), g = (int) (ag + (bg - ag) * k), bl = (int) (ab + (bb - ab) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }
}
