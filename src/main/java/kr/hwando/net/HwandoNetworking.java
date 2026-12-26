package kr.hwando.net;

import kr.hwando.HwandoArt;
import kr.hwando.combat.HwandoManager;
import kr.hwando.combat.HwandoState;
import kr.hwando.item.HwandoItem;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class HwandoNetworking {
	/** C2S: 좌클릭 입력. 적을 맞힌 공격은 바닐라 공격 패킷으로 오므로 여기에는 없다. */
	public static final Identifier INPUT = HwandoArt.id("input");
	/** S2C: 스태미나와 상태. {uuid, 비트(1 납도, 2 탈진), 스태미나} */
	public static final Identifier STATE = HwandoArt.id("state");
	/** S2C: 본인에게만 보이는 연출. */
	public static final Identifier EFFECT = HwandoArt.id("effect");

	/** 허공 베기. */
	public static final byte INPUT_SWING = 0;
	/** 블록을 때리느라 뽑음. 스태미나는 쓰지 않는다. */
	public static final byte INPUT_DRAW = 1;

	public static final byte EFFECT_GUARD_HIT = 0;
	public static final byte EFFECT_GUARD_BREAK = 1;

	public static final int FLAG_SHEATHED = 1;
	public static final int FLAG_EXHAUSTED = 2;

	private HwandoNetworking() {
	}

	public static void registerServer() {
		ServerPlayNetworking.registerGlobalReceiver(INPUT, (server, player, handler, buf, sender) -> {
			byte input = buf.readByte();
			server.execute(() -> {
				if (!player.isAlive() || player.isSpectator() || !HwandoItem.isHwando(player.getMainHandStack())) {
					return;
				}
				if (input == INPUT_SWING) {
					HwandoManager.attack(player);
				} else if (input == INPUT_DRAW && !HwandoManager.get(player).exhausted()) {
					HwandoManager.draw(player);
				}
			});
		});
	}

	public static void sendState(ServerPlayerEntity receiver, ServerPlayerEntity subject, HwandoState state) {
		if (ServerPlayNetworking.canSend(receiver, STATE)) {
			ServerPlayNetworking.send(receiver, STATE, write(subject, state));
		}
	}

	public static void sendStateToTrackers(ServerPlayerEntity subject, HwandoState state) {
		for (ServerPlayerEntity watcher : PlayerLookup.tracking(subject)) {
			if (watcher != subject) {
				sendState(watcher, subject, state);
			}
		}
	}

	public static void sendEffect(ServerPlayerEntity player, byte effect) {
		if (ServerPlayNetworking.canSend(player, EFFECT)) {
			PacketByteBuf buf = PacketByteBufs.create();
			buf.writeByte(effect);
			ServerPlayNetworking.send(player, EFFECT, buf);
		}
	}

	private static PacketByteBuf write(ServerPlayerEntity subject, HwandoState state) {
		PacketByteBuf buf = PacketByteBufs.create();
		buf.writeUuid(subject.getUuid());
		buf.writeByte((state.sheathed() ? FLAG_SHEATHED : 0) | (state.exhausted() ? FLAG_EXHAUSTED : 0));
		buf.writeFloat(state.stamina());
		return buf;
	}
}
