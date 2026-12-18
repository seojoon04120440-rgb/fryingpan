package com.ares_spear.client.render;

import com.ares_spear.AresSpearMod;
import com.ares_spear.ModPackets;
import com.ares_spear.client.CameraShake;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * World-space effects drawn after translucent geometry with the additive "eyes" layer:
 * ritual rune circle and rift, crimson lightning, shockwave rings, the Ares emblem ring of the
 * roar, thrust slash trails, ascension / claim pillars, execution bursts and spark links.
 * Textures are greyscale (brightness = intensity) and tinted per vertex.
 */
public final class VfxRenderer {
    private static final Identifier RUNE = AresSpearMod.id("textures/vfx/rune_circle.png");
    private static final Identifier EMBLEM = AresSpearMod.id("textures/vfx/ares_emblem.png");
    private static final Identifier SHOCK = AresSpearMod.id("textures/vfx/shockwave.png");
    private static final Identifier BEAM = AresSpearMod.id("textures/vfx/beam.png");
    private static final Identifier GLOWTEX = AresSpearMod.id("textures/vfx/glow.png");

    private static final List<Fx> FX = new ArrayList<>();
    private static final Random RNG = Random.create();

    private static final class Fx {
        final int type;
        final Vec3d pos;
        final float a, b, c;
        final int life;
        int age;
        final long seed;

        Fx(int type, Vec3d pos, float a, float b, float c, int life) {
            this.type = type;
            this.pos = pos;
            this.a = a;
            this.b = b;
            this.c = c;
            this.life = life;
            this.seed = RNG.nextLong();
        }

        float t(float tickDelta) {
            return MathHelper.clamp((age + tickDelta) / life, 0f, 1f);
        }
    }

    private VfxRenderer() {}

    public static void spawn(int type, Vec3d pos, float a, float b, float c) {
        int life = switch (type) {
            case ModPackets.FX_RUNE_CIRCLE -> (int) b;
            case ModPackets.FX_RIFT -> (int) b;
            case ModPackets.FX_CRIMSON_BOLT -> 14;
            case ModPackets.FX_SHOCKWAVE -> Math.max(4, (int) c);
            case ModPackets.FX_ROAR_RING -> 22;
            case ModPackets.FX_THRUST_TRAIL -> 7;
            case ModPackets.FX_ASCENSION -> 30;
            case ModPackets.FX_EXECUTION -> 12;
            case ModPackets.FX_CLAIM -> 40;
            case ModPackets.FX_SPARK_LINK -> 5;
            default -> 10;
        };
        FX.add(new Fx(type, pos, a, b, c, life));
        shakeFor(type, pos, a, b);
    }

    private static void shakeFor(int type, Vec3d pos, float a, float b) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        double d = mc.player.getPos().distanceTo(pos);
        float k = (float) MathHelper.clamp(1.0 - d / 40.0, 0.0, 1.0);
        switch (type) {
            case ModPackets.FX_CRIMSON_BOLT -> CameraShake.add(2.6f * k, 26);
            case ModPackets.FX_SHOCKWAVE -> CameraShake.add(Math.min(2.2f, b * 0.22f) * (float) MathHelper.clamp(1.0 - d / (b * 3 + 6), 0, 1), 12);
            case ModPackets.FX_ROAR_RING -> CameraShake.add(1.0f * k, 16);
            case ModPackets.FX_CLAIM -> CameraShake.add(2.4f * k, 30);
            case ModPackets.FX_EXECUTION -> CameraShake.add(0.6f * (float) MathHelper.clamp(1.0 - d / 12.0, 0, 1), 6);
            default -> {
            }
        }
    }

    public static void tick() {
        Iterator<Fx> it = FX.iterator();
        while (it.hasNext()) {
            Fx f = it.next();
            if (++f.age > f.life) it.remove();
        }
    }

    public static void clear() {
        FX.clear();
    }

    public static void render(WorldRenderContext ctx) {
        if (FX.isEmpty() || ctx.consumers() == null) return;
        MatrixStack ms = ctx.matrixStack();
        Vec3d cam = ctx.camera().getPos();
        float td = ctx.tickDelta();
        VertexConsumerProvider consumers = ctx.consumers();
        ms.push();
        ms.translate(-cam.x, -cam.y, -cam.z);
        for (Fx f : FX) {
            float t = f.t(td);
            switch (f.type) {
                case ModPackets.FX_RUNE_CIRCLE -> runeCircle(ms, consumers, f, t, td);
                case ModPackets.FX_RIFT -> rift(ms, consumers, cam, f, t);
                case ModPackets.FX_CRIMSON_BOLT -> bolt(ms, consumers, cam, f, t);
                case ModPackets.FX_SHOCKWAVE -> shockwave(ms, consumers, f, t);
                case ModPackets.FX_ROAR_RING -> roar(ms, consumers, f, t, td);
                case ModPackets.FX_THRUST_TRAIL -> trail(ms, consumers, cam, f, t);
                case ModPackets.FX_ASCENSION -> pillar(ms, consumers, cam, f, t, 4.5f, 1.6f, 1.0f);
                case ModPackets.FX_CLAIM -> {
                    pillar(ms, consumers, cam, f, t, 28f, 2.6f, 1.0f);
                    flat(ms, consumers, EMBLEM, f.pos.add(0, -0.95, 0), 1.5f + 5f * ease(t), (f.age + td) * 3f, 1f - t, 1f, 0.25f, 0.15f);
                }
                case ModPackets.FX_EXECUTION -> burst(ms, consumers, cam, f, t);
                case ModPackets.FX_SPARK_LINK -> beam(ms, consumers, cam, f.pos, new Vec3d(f.a, f.b, f.c), 0.12f * (1 - t),
                        1f, 0.2f, 0.15f, 1f - t);
                default -> {
                }
            }
        }
        ms.pop();
        if (consumers instanceof VertexConsumerProvider.Immediate imm) imm.draw();
    }

    private static float ease(float t) {
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    // ------------------------------------------------------------------ primitives
    private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3d p0, Vec3d p1, Vec3d p2, Vec3d p3,
                             float r, float g, float b, float a) {
        int light = LightmapTextureManager.MAX_LIGHT_COORDINATE;
        int ov = OverlayTexture.DEFAULT_UV;
        float cr = r * a, cg = g * a, cb = b * a; // additive: brightness carries the fade
        vc.vertex(m, (float) p0.x, (float) p0.y, (float) p0.z).color(cr, cg, cb, 1f).texture(0, 0).overlay(ov).light(light).normal(n, 0, 1, 0).next();
        vc.vertex(m, (float) p1.x, (float) p1.y, (float) p1.z).color(cr, cg, cb, 1f).texture(1, 0).overlay(ov).light(light).normal(n, 0, 1, 0).next();
        vc.vertex(m, (float) p2.x, (float) p2.y, (float) p2.z).color(cr, cg, cb, 1f).texture(1, 1).overlay(ov).light(light).normal(n, 0, 1, 0).next();
        vc.vertex(m, (float) p3.x, (float) p3.y, (float) p3.z).color(cr, cg, cb, 1f).texture(0, 1).overlay(ov).light(light).normal(n, 0, 1, 0).next();
    }

    /** Flat textured square on the ground, rotated by {@code rot} degrees. Drawn on both sides. */
    private static void flat(MatrixStack ms, VertexConsumerProvider consumers, Identifier tex, Vec3d c, float radius,
                             float rot, float alpha, float r, float g, float b) {
        if (alpha <= 0.01f) return;
        VertexConsumer vc = consumers.getBuffer(RenderLayer.getEyes(tex));
        Matrix4f m = ms.peek().getPositionMatrix();
        Matrix3f n = ms.peek().getNormalMatrix();
        double cs = Math.cos(Math.toRadians(rot)) * radius, sn = Math.sin(Math.toRadians(rot)) * radius;
        Vec3d p0 = c.add(-cs + sn, 0, -sn - cs);
        Vec3d p1 = c.add(cs + sn, 0, sn - cs);
        Vec3d p2 = c.add(cs - sn, 0, sn + cs);
        Vec3d p3 = c.add(-cs - sn, 0, -sn + cs);
        quad(vc, m, n, p0, p1, p2, p3, r, g, b, alpha);
        quad(vc, m, n, p3, p2, p1, p0, r, g, b, alpha);
    }

    /** Camera-facing ribbon from a to b. */
    private static void beam(MatrixStack ms, VertexConsumerProvider consumers, Vec3d cam, Vec3d a, Vec3d b, float width,
                             float r, float g, float bl, float alpha) {
        if (alpha <= 0.01f || width <= 0.001f) return;
        VertexConsumer vc = consumers.getBuffer(RenderLayer.getEyes(BEAM));
        Matrix4f m = ms.peek().getPositionMatrix();
        Matrix3f n = ms.peek().getNormalMatrix();
        Vec3d dir = b.subtract(a);
        Vec3d mid = a.add(b).multiply(0.5);
        Vec3d side = dir.crossProduct(cam.subtract(mid));
        if (side.lengthSquared() < 1e-8) side = new Vec3d(1, 0, 0);
        side = side.normalize().multiply(width * 0.5);
        quad(vc, m, n, a.subtract(side), a.add(side), b.add(side), b.subtract(side), r, g, bl, alpha);
    }

    // ------------------------------------------------------------------ effects
    private static void runeCircle(MatrixStack ms, VertexConsumerProvider cons, Fx f, float t, float td) {
        float in = MathHelper.clamp(t * f.life / 12f, 0f, 1f);
        float out = MathHelper.clamp((1f - t) * f.life / 20f, 0f, 1f);
        float a = Math.min(in, out);
        float spin = (f.age + td) * 1.4f;
        float pulse = 0.75f + 0.25f * MathHelper.sin((f.age + td) * 0.4f);
        float r = f.a * (0.4f + 0.6f * ease(in));
        flat(cons, ms, RUNE, f.pos, r, spin, a * pulse, 1f, 0.15f, 0.1f);
        flat(cons, ms, RUNE, f.pos.add(0, 0.01, 0), r * 0.58f, -spin * 1.7f, a * pulse * 0.9f, 1f, 0.35f, 0.15f);
        flat(cons, ms, GLOWTEX, f.pos.add(0, 0.02, 0), r * 1.3f, 0, a * 0.35f, 0.8f, 0.05f, 0.05f);
    }

    private static void flat(VertexConsumerProvider cons, MatrixStack ms, Identifier tex, Vec3d c, float radius, float rot,
                             float alpha, float r, float g, float b) {
        flat(ms, cons, tex, c, radius, rot, alpha, r, g, b);
    }

    private static void rift(MatrixStack ms, VertexConsumerProvider cons, Vec3d cam, Fx f, float t) {
        float h = 0.6f + f.a * ease(t);
        Random rr = Random.create(f.seed + f.age / 2);
        Vec3d base = f.pos.add(0, 0.4, 0);
        Vec3d prev = base;
        int segs = 10;
        for (int i = 1; i <= segs; i++) {
            float k = i / (float) segs;
            Vec3d next = base.add((rr.nextFloat() - 0.5) * 0.35 * (1 - k * 0.3), h * k, (rr.nextFloat() - 0.5) * 0.35 * (1 - k * 0.3));
            float w = 0.55f * MathHelper.sin(k * (float) Math.PI) * (0.6f + 0.4f * t);
            beam(ms, cons, cam, prev, next, w * 2.2f, 0.7f, 0.02f, 0.05f, 0.6f);
            beam(ms, cons, cam, prev, next, w * 0.6f, 1f, 0.5f, 0.35f, 0.9f);
            prev = next;
        }
    }

    private static void bolt(MatrixStack ms, VertexConsumerProvider cons, Vec3d cam, Fx f, float t) {
        float flicker = (f.age % 3 == 2) ? 0.35f : 1f;
        float a = (1f - t) * flicker;
        Random rr = Random.create(f.seed + f.age / 3);
        Vec3d top = f.pos.add(0, f.a, 0);
        Vec3d prev = top;
        int segs = 18;
        for (int i = 1; i <= segs; i++) {
            float k = i / (float) segs;
            Vec3d next = top.add((rr.nextFloat() - 0.5) * 2.4 * (1 - k), -f.a * k, (rr.nextFloat() - 0.5) * 2.4 * (1 - k));
            if (i == segs) next = f.pos;
            beam(ms, cons, cam, prev, next, 1.6f, 0.9f, 0.04f, 0.06f, a);
            beam(ms, cons, cam, prev, next, 0.45f, 1f, 0.75f, 0.6f, a);
            if (rr.nextFloat() < 0.25f) {
                Vec3d branch = next.add((rr.nextFloat() - 0.5) * 4, -2 - rr.nextFloat() * 3, (rr.nextFloat() - 0.5) * 4);
                beam(ms, cons, cam, next, branch, 0.5f, 1f, 0.1f, 0.1f, a * 0.7f);
            }
            prev = next;
        }
        flat(ms, cons, GLOWTEX, f.pos.add(0, 0.05, 0), 4f + 3f * t, 0, a, 1f, 0.2f, 0.1f);
    }

    private static void shockwave(MatrixStack ms, VertexConsumerProvider cons, Fx f, float t) {
        float r = f.a + (f.b - f.a) * ease(t);
        float a = (1f - t) * (1f - t);
        flat(ms, cons, SHOCK, f.pos, r, f.seed % 360, a, 1f, 0.25f, 0.12f);
        flat(ms, cons, SHOCK, f.pos.add(0, 0.02, 0), r * 0.92f, (f.seed + 90) % 360, a * 0.6f, 1f, 0.75f, 0.45f);
    }

    private static void roar(MatrixStack ms, VertexConsumerProvider cons, Fx f, float t, float td) {
        float grow = ease(MathHelper.clamp(t * 2.2f, 0f, 1f));
        float a = t < 0.45f ? 1f : (1f - t) / 0.55f;
        flat(ms, cons, EMBLEM, f.pos, 1.2f + (f.a * 0.55f) * grow, (f.age + td) * 2f, a, 1f, 0.12f, 0.08f);
        flat(ms, cons, EMBLEM, f.pos.add(0, 0.01, 0), 0.8f + 2.5f * grow, -(f.age + td) * 3f, a * 0.8f, 1f, 0.6f, 0.25f);
        flat(ms, cons, SHOCK, f.pos.add(0, 0.02, 0), f.a * grow, 0, a * 0.7f, 1f, 0.2f, 0.1f);
    }

    private static void trail(MatrixStack ms, VertexConsumerProvider cons, Vec3d cam, Fx f, float t) {
        Vec3d end = new Vec3d(f.a, f.b, f.c);
        float a = 1f - t;
        float w = 0.55f * (1f - t * 0.7f);
        Vec3d start = f.pos.add(end.subtract(f.pos).multiply(t * 0.35));
        beam(ms, cons, cam, start, end, w, 0.95f, 0.08f, 0.1f, a);
        beam(ms, cons, cam, start, end, w * 0.3f, 1f, 0.8f, 0.7f, a);
    }

    private static void pillar(MatrixStack ms, VertexConsumerProvider cons, Vec3d cam, Fx f, float t, float height, float width, float strength) {
        float a = (t < 0.15f ? t / 0.15f : (1f - t) / 0.85f) * strength;
        Vec3d bottom = f.pos.add(0, -1.0, 0);
        Vec3d top = f.pos.add(0, height * (0.4f + 0.6f * ease(Math.min(1f, t * 3f))), 0);
        beam(ms, cons, cam, bottom, top, width * (1f + t), 0.9f, 0.05f, 0.06f, a);
        beam(ms, cons, cam, bottom, top, width * 0.35f, 1f, 0.7f, 0.5f, a);
        flat(ms, cons, GLOWTEX, bottom.add(0, 0.05, 0), width * 2.5f, 0, a, 1f, 0.15f, 0.1f);
    }

    private static void burst(MatrixStack ms, VertexConsumerProvider cons, Vec3d cam, Fx f, float t) {
        float a = 1f - t;
        float r = 0.4f + 2.2f * ease(t);
        Random rr = Random.create(f.seed);
        for (int i = 0; i < 10; i++) {
            Vec3d d = new Vec3d(rr.nextFloat() - 0.5, rr.nextFloat() - 0.3, rr.nextFloat() - 0.5).normalize();
            beam(ms, cons, cam, f.pos.add(d.multiply(r * 0.3)), f.pos.add(d.multiply(r)), 0.18f * a, 1f, 0.1f, 0.1f, a);
        }
        flat(ms, cons, SHOCK, f.pos, r, 0, a, 1f, 0.2f, 0.12f);
    }
}
