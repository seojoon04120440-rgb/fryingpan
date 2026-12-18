package com.ares_spear;

import com.ares_spear.combat.AresCombatHandler;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/**
 * Network protocol.
 * C2S: thrust, roar, slam_trigger
 * S2C: sync_state (rage, stage, cooldowns, charging, combo, event flags),
 *      play_anim (player motion for everyone who sees the player), vfx (world effects + camera shake)
 */
public final class ModPackets {
    public static final Identifier THRUST = AresSpearMod.id("thrust");
    public static final Identifier ROAR = AresSpearMod.id("roar");
    public static final Identifier SLAM_TRIGGER = AresSpearMod.id("slam_trigger");

    public static final Identifier SYNC_STATE = AresSpearMod.id("sync_state");
    public static final Identifier PLAY_ANIM = AresSpearMod.id("play_anim");
    public static final Identifier VFX = AresSpearMod.id("vfx");

    // vfx types
    public static final int FX_RUNE_CIRCLE = 0;    // a = radius, b = duration ticks
    public static final int FX_CRIMSON_BOLT = 1;   // a = height
    public static final int FX_SHOCKWAVE = 2;      // a = start radius, b = end radius, c = duration ticks
    public static final int FX_ROAR_RING = 3;      // a = radius
    public static final int FX_THRUST_TRAIL = 4;   // (a, b, c) = end point
    public static final int FX_ASCENSION = 5;
    public static final int FX_EXECUTION = 6;
    public static final int FX_CLAIM = 7;
    public static final int FX_SPARK_LINK = 8;     // (a, b, c) = other end
    public static final int FX_RIFT = 9;           // a = height, b = duration

    private ModPackets() {}

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(THRUST, (server, player, handler, buf, sender) ->
                server.execute(() -> AresCombatHandler.tryThrust(player)));
        ServerPlayNetworking.registerGlobalReceiver(ROAR, (server, player, handler, buf, sender) ->
                server.execute(() -> AresCombatHandler.tryRoar(player)));
        ServerPlayNetworking.registerGlobalReceiver(SLAM_TRIGGER, (server, player, handler, buf, sender) ->
                server.execute(() -> AresCombatHandler.tryStartSlam(player, 1.0f)));
    }

    // ------------------------------------------------------------------ S2C helpers
    public static void sendState(ServerPlayerEntity player, HeirState s) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeFloat(s.rage);
        buf.writeByte(s.stage);
        buf.writeShort(s.thrustCd);
        buf.writeShort(s.roarCd);
        buf.writeShort(s.slamCd);
        buf.writeBoolean(s.slamming());
        buf.writeShort(s.combo);
        buf.writeShort(s.comboTimer);
        buf.writeInt(s.pendingFlags);
        ServerPlayNetworking.send(player, SYNC_STATE, buf);
        s.pendingFlags = 0;
        s.dirty = false;
    }

    /** Plays a player motion on every client that can see {@code player}. */
    public static void playAnim(ServerPlayerEntity player, String anim, boolean includeSelf) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(player.getId());
        buf.writeString(anim);
        for (ServerPlayerEntity p : PlayerLookup.tracking(player)) {
            if (p != player) ServerPlayNetworking.send(p, PLAY_ANIM, copy(buf));
        }
        if (includeSelf) ServerPlayNetworking.send(player, PLAY_ANIM, copy(buf));
    }

    public static void vfx(ServerWorld world, int type, Vec3d pos, float a, float b, float c, Entity except) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeByte(type);
        buf.writeDouble(pos.x);
        buf.writeDouble(pos.y);
        buf.writeDouble(pos.z);
        buf.writeFloat(a);
        buf.writeFloat(b);
        buf.writeFloat(c);
        for (ServerPlayerEntity p : PlayerLookup.around(world, pos, 96)) {
            if (p != except) ServerPlayNetworking.send(p, VFX, copy(buf));
        }
    }

    public static void vfx(ServerWorld world, int type, Vec3d pos, float a, float b, float c) {
        vfx(world, type, pos, a, b, c, null);
    }

    private static PacketByteBuf copy(PacketByteBuf buf) {
        return new PacketByteBuf(buf.copy());
    }
}
