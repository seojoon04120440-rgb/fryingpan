package kr.gravityvector.network;

import kr.gravityvector.GravityVectorMod;
import kr.gravityvector.power.AbilityManager;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;

/**
 * 패킷.
 * <pre>
 * C2S action  : byte action (0 중력 / 1 반사 / 2 특이점), boolean pressed, boolean sneaking
 * S2C gravity : varint entityId, byte direction (Direction ordinal)
 * </pre>
 */
public final class GvNetworking {
	public static final Identifier C2S_ACTION = GravityVectorMod.id("action");
	public static final Identifier S2C_GRAVITY = GravityVectorMod.id("gravity");

	private GvNetworking() {
	}

	public static void registerServerReceivers() {
		ServerPlayNetworking.registerGlobalReceiver(C2S_ACTION, (server, player, handler, buf, responseSender) -> {
			byte action = buf.readByte();
			boolean pressed = buf.readBoolean();
			boolean sneaking = buf.readBoolean();
			server.execute(() -> AbilityManager.onAction(player, action, pressed, sneaking));
		});
	}

	public static void sendGravity(ServerPlayerEntity to, int entityId, Direction dir) {
		PacketByteBuf buf = PacketByteBufs.create();
		buf.writeVarInt(entityId);
		buf.writeByte(dir.ordinal());
		ServerPlayNetworking.send(to, S2C_GRAVITY, buf);
	}
}
