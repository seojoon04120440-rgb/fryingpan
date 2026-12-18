package com.ares_spear;

import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Per-player combat state of an heir of Ares (server side, one instance per online player).
 *
 * Bloodlust (rage) 0..100:
 *   stage 0 = 0, stage 1 = 1..39 (rune pulse), stage 2 = 40..79 (battle heat, Speed I + Strength I),
 *   stage 3 = 80..100 (Heir Awakened: Speed II + Strength II + Resistance I, aura burst, aggro pressure).
 */
public final class HeirState {
    // sync event flags (S2C sync_state)
    public static final int EV_RITUAL_START = 1;
    public static final int EV_RITUAL_DESCEND = 1 << 1;
    public static final int EV_CLAIM = 1 << 2;
    public static final int EV_ASCENSION = 1 << 3;
    public static final int EV_EXECUTION = 1 << 4;
    public static final int EV_SLAM_IMPACT = 1 << 5;
    public static final int EV_GUARD_BREAK = 1 << 6;
    public static final int EV_ROAR = 1 << 7;

    public static final int THRUST_COOLDOWN = 12;
    public static final int ROAR_COOLDOWN = 200;
    public static final int SLAM_COOLDOWN = 140;
    public static final int SLAM_MIN_CHARGE = 10;

    public float rage;
    public int stage;
    /** ticks before rage starts to drain; refreshed by hits, extended by the kill combo */
    public int grace;
    public int combo;
    public int comboTimer;
    public int thrustCd;
    public int roarCd;
    public int slamCd;
    public int ascendCd;

    // meteor slam
    public static final int SLAM_NONE = 0, SLAM_LEAP = 1, SLAM_DIVE = 2;
    public int slamPhase = SLAM_NONE;
    public int slamTicks;
    public float slamCharge;
    public int noFallTicks;

    public int pendingFlags;
    public boolean dirty = true;
    public int syncTimer;
    public Vec3d lastPos = Vec3d.ZERO;
    public int auraTick;

    public void addRage(float amount) {
        rage = MathHelper.clamp(rage + amount, 0f, 100f);
        grace = Math.max(grace, graceTicks());
        dirty = true;
    }

    public int graceTicks() {
        return 60 + Math.min(combo, 8) * 15;
    }

    public static int stageOf(float rage) {
        if (rage <= 0.001f) return 0;
        if (rage < 40f) return 1;
        if (rage < 80f) return 2;
        return 3;
    }

    public void flag(int f) {
        pendingFlags |= f;
        dirty = true;
    }

    public boolean slamming() {
        return slamPhase != SLAM_NONE;
    }
}
