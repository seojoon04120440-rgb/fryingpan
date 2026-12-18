package com.ares_spear.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

/** Short camera shakes for impacts (applied in CameraMixin). Degrees of yaw/pitch jitter. */
public final class CameraShake {
    private static float intensity;
    private static int ticks;
    private static int total = 1;

    private CameraShake() {}

    public static void add(float strength, int duration) {
        if (strength * 1.0f >= current()) {
            intensity = strength;
            ticks = duration;
            total = Math.max(1, duration);
        }
    }

    public static void tick() {
        if (ticks > 0) ticks--;
    }

    private static float current() {
        return ticks <= 0 ? 0f : intensity * (ticks / (float) total);
    }

    public static float yaw(float tickDelta) {
        float s = current();
        if (s <= 0) return 0;
        float t = time(tickDelta);
        return (MathHelper.sin(t * 37.0f) + 0.5f * MathHelper.sin(t * 71.0f)) * s;
    }

    public static float pitch(float tickDelta) {
        float s = current();
        if (s <= 0) return 0;
        float t = time(tickDelta);
        return (MathHelper.cos(t * 29.0f) + 0.5f * MathHelper.sin(t * 53.0f)) * s * 0.7f;
    }

    private static float time(float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.world == null ? 0 : ((mc.world.getTime() % 100000L) + tickDelta) / 20f;
    }
}
