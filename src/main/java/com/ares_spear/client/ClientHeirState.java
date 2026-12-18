package com.ares_spear.client;

import com.ares_spear.HeirState;
import net.minecraft.network.PacketByteBuf;

/** What the local player's client knows about its own heir state (synced by sync_state). */
public final class ClientHeirState {
    public static float rage;
    public static float shownRage;
    public static int stage;
    public static int thrustCd, roarCd, slamCd;
    public static boolean slamming;
    public static int combo;
    public static int comboTimer;

    /** local prediction so a held left click never waits for the server */
    public static int localThrustCd;

    // event timers (ticks remaining) for HUD flashes
    public static int ascensionFlash;
    public static int executionPop;
    public static int guardBreakPop;
    public static int claimFlash;
    public static int ritualFlash;
    public static int comboPop;
    public static int slamFlash;

    private ClientHeirState() {}

    public static void read(PacketByteBuf buf) {
        rage = buf.readFloat();
        stage = buf.readByte();
        thrustCd = buf.readShort();
        roarCd = buf.readShort();
        slamCd = buf.readShort();
        slamming = buf.readBoolean();
        int newCombo = buf.readShort();
        comboTimer = buf.readShort();
        int flags = buf.readInt();
        if (newCombo > combo) comboPop = 10;
        combo = newCombo;
        if ((flags & HeirState.EV_ASCENSION) != 0) {
            ascensionFlash = 30;
            CameraShake.add(1.4f, 18);
        }
        if ((flags & HeirState.EV_EXECUTION) != 0) executionPop = 22;
        if ((flags & HeirState.EV_GUARD_BREAK) != 0) guardBreakPop = 24;
        if ((flags & HeirState.EV_CLAIM) != 0) {
            claimFlash = 50;
            CameraShake.add(2.2f, 30);
        }
        if ((flags & (HeirState.EV_RITUAL_START | HeirState.EV_RITUAL_DESCEND)) != 0) ritualFlash = 24;
        if ((flags & HeirState.EV_SLAM_IMPACT) != 0) slamFlash = 10;
    }

    public static void tick() {
        if (localThrustCd > 0) localThrustCd--;
        if (roarCd > 0) roarCd--;
        if (slamCd > 0) slamCd--;
        if (thrustCd > 0) thrustCd--;
        if (comboTimer > 0) comboTimer--;
        if (ascensionFlash > 0) ascensionFlash--;
        if (executionPop > 0) executionPop--;
        if (guardBreakPop > 0) guardBreakPop--;
        if (claimFlash > 0) claimFlash--;
        if (ritualFlash > 0) ritualFlash--;
        if (comboPop > 0) comboPop--;
        if (slamFlash > 0) slamFlash--;
        shownRage += (rage - shownRage) * 0.25f;
    }

    /** 0..1 glow of the spear's runes for the local player: brighter with bloodlust, pulsing. */
    public static float stageGlow(float time) {
        float base = stage / 3f;
        return Math.min(1f, base * (0.75f + 0.25f * (float) Math.sin(time * (2.0 + stage * 1.5))));
    }

    public static void reset() {
        rage = shownRage = 0;
        stage = 0;
        thrustCd = roarCd = slamCd = localThrustCd = 0;
        combo = comboTimer = 0;
        slamming = false;
    }
}
