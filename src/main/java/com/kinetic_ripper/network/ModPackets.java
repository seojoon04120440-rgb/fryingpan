package com.kinetic_ripper.network;

import com.kinetic_ripper.KineticRipperMod;
import com.kinetic_ripper.combat.RipperCombat;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** 패킷 이름과 서버 쪽 송수신. 클라이언트 수신은 KineticRipperClient 가 맡는다. */
public final class ModPackets {
	// C2S
	public static final Identifier HOOK_FIRE = KineticRipperMod.id("hook_fire");
	public static final Identifier HOOK_RELEASE = KineticRipperMod.id("hook_release");
	public static final Identifier COMBO_ATTACK = KineticRipperMod.id("ripper_combo_attack");
	public static final Identifier OVERDRIVE = KineticRipperMod.id("ripper_overdrive");
	// S2C
	public static final Identifier SYNC_STATE = KineticRipperMod.id("sync_ripper_state");
	public static final Identifier FX = KineticRipperMod.id("ripper_fx");

	private ModPackets() {
	}

	/** ripper_fx 의 종류. 순서가 곧 번호라서 중간에 끼워 넣지 않는다. */
	public enum Fx {
		SLASH_RIGHT, SLASH_LEFT, FINISHER, HIT, VENT, DIVE_START, DIVE_IMPACT, OVERDRIVE_START, OVERDRIVE_PULSE, OVERDRIVE_END,
		HOOK_SHOOT, HOOK_LATCH, HOOK_RELEASE;

		private static final Fx[] VALUES = values();

		public static Fx byId(int id) {
			return VALUES[Math.floorMod(id, VALUES.length)];
		}
	}

	public static void registerServer() {
		ServerPlayNetworking.registerGlobalReceiver(HOOK_FIRE, (server, player, handler, buf, sender) ->
				server.execute(() -> RipperCombat.fireHook(player)));
		ServerPlayNetworking.registerGlobalReceiver(HOOK_RELEASE, (server, player, handler, buf, sender) ->
				server.execute(() -> RipperCombat.releaseHook(player)));
		ServerPlayNetworking.registerGlobalReceiver(COMBO_ATTACK, (server, player, handler, buf, sender) ->
				server.execute(() -> RipperCombat.comboAttack(player)));
		ServerPlayNetworking.registerGlobalReceiver(OVERDRIVE, (server, player, handler, buf, sender) ->
				server.execute(() -> RipperCombat.startOverdrive(player)));
	}

	/** @param onlyTo null 이면 본인과 주변 모두에게 보낸다. */
	public static void sendState(ServerPlayerEntity owner, ServerPlayerEntity onlyTo, float rpm, int combo, boolean hookActive, int hookId, int overdrive) {
		PacketByteBuf buf = PacketByteBufs.create();
		buf.writeVarInt(owner.getId());
		buf.writeFloat(rpm);
		buf.writeByte(combo);
		buf.writeBoolean(hookActive);
		buf.writeInt(hookId);
		buf.writeVarInt(overdrive);
		if (onlyTo != null) {
			ServerPlayNetworking.send(onlyTo, SYNC_STATE, buf);
			return;
		}
		broadcast(owner, SYNC_STATE, buf, true);
	}

	/**
	 * @param points 맞은 자리들 (스파크를 튀길 곳)
	 * @param toSelf 본인에게도 보낼지. 베기 모션은 본인 화면에서 먼저 재생하므로 보내지 않는다.
	 */
	public static void sendFx(ServerPlayerEntity owner, Fx fx, Vec3d pos, float yaw, float power, List<Vec3d> points, boolean toSelf) {
		PacketByteBuf buf = PacketByteBufs.create();
		buf.writeByte(fx.ordinal());
		buf.writeVarInt(owner.getId());
		buf.writeDouble(pos.x);
		buf.writeDouble(pos.y);
		buf.writeDouble(pos.z);
		buf.writeFloat(yaw);
		buf.writeFloat(power);
		int count = Math.min(points.size(), 24);
		buf.writeByte(count);
		for (int i = 0; i < count; i++) {
			Vec3d p = points.get(i).subtract(pos);
			buf.writeFloat((float) p.x);
			buf.writeFloat((float) p.y);
			buf.writeFloat((float) p.z);
		}
		broadcast(owner, FX, buf, toSelf);
	}

	private static void broadcast(ServerPlayerEntity owner, Identifier id, PacketByteBuf buf, boolean toSelf) {
		for (ServerPlayerEntity other : PlayerLookup.tracking(owner)) {
			if (other != owner) {
				ServerPlayNetworking.send(other, id, PacketByteBufs.copy(buf));
			}
		}
		if (toSelf && owner.networkHandler != null) {
			ServerPlayNetworking.send(owner, id, buf);
		}
	}
}
