package com.forearm_saw_gauntlet.network;

import com.forearm_saw_gauntlet.ForearmSawGauntletMod;
import com.forearm_saw_gauntlet.combat.GauntletCombat;
import com.forearm_saw_gauntlet.item.GauntletPhase;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

/** 패킷 이름과 서버 쪽 송수신. 클라이언트 수신은 ForearmSawGauntletClient 가 맡는다. */
public final class ModPackets {
	// C2S
	public static final Identifier DEPLOY_DASH = ForearmSawGauntletMod.id("deploy_dash");
	public static final Identifier SWING = ForearmSawGauntletMod.id("swing");
	public static final Identifier OVERLOAD = ForearmSawGauntletMod.id("overload");
	// S2C
	public static final Identifier SYNC_STATE = ForearmSawGauntletMod.id("sync_state");
	public static final Identifier FX = ForearmSawGauntletMod.id("fx");

	private ModPackets() {
	}

	/** fx 의 종류. 순서가 곧 번호라서 중간에 끼워 넣지 않는다. */
	public enum Fx {
		DASH, SWING_RIGHT, SWING_LEFT, SWING_BACK, HIT, DASH_HIT, OVERLOAD_START, OVERLOAD_BLAST, RETRACT;

		private static final Fx[] VALUES = values();

		public static Fx byId(int id) {
			return VALUES[Math.floorMod(id, VALUES.length)];
		}
	}

	public static void registerServer() {
		ServerPlayNetworking.registerGlobalReceiver(DEPLOY_DASH, (server, player, handler, buf, sender) ->
				server.execute(() -> GauntletCombat.deployDash(player)));
		ServerPlayNetworking.registerGlobalReceiver(SWING, (server, player, handler, buf, sender) -> {
			int side = buf.readByte();
			server.execute(() -> GauntletCombat.swing(player, side));
		});
		ServerPlayNetworking.registerGlobalReceiver(OVERLOAD, (server, player, handler, buf, sender) ->
				server.execute(() -> GauntletCombat.overload(player)));
	}

	/** @param onlyTo null 이면 본인과 주변 모두에게 보낸다. */
	public static void sendState(ServerPlayerEntity owner, ServerPlayerEntity onlyTo, GauntletPhase phase, int hold, int dashCooldown, int cooldown) {
		PacketByteBuf buf = PacketByteBufs.create();
		buf.writeVarInt(owner.getId());
		buf.writeByte(phase.ordinal());
		buf.writeVarInt(hold);
		buf.writeVarInt(dashCooldown);
		buf.writeVarInt(cooldown);
		if (onlyTo != null) {
			ServerPlayNetworking.send(onlyTo, SYNC_STATE, buf);
			return;
		}
		broadcast(owner, SYNC_STATE, buf, true);
	}

	/**
	 * @param points 맞은 자리들 (스파크를 튀길 곳)
	 * @param toSelf 본인에게도 보낼지. 본인 화면에서 먼저 재생한 동작은 보내지 않는다.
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
