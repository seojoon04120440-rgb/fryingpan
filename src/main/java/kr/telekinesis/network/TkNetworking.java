package kr.telekinesis.network;

import kr.telekinesis.TelekinesisMod;
import kr.telekinesis.power.CoreTier;
import kr.telekinesis.power.MasteryData;
import kr.telekinesis.power.TelekinesisBalance;
import kr.telekinesis.power.TelekinesisManager;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 패킷 정의.
 * <pre>
 * C2S key     : boolean pressed, boolean sneaking        (V 키 누름/뗌)
 * S2C mastery : varint xp, float strain, varint maxStrain, varint overload, byte core(-1 없음)
 * S2C link    : varint targetId, varint ownerId, byte state(0 해제 / 1 부유 / 2 투척)
 * </pre>
 */
public final class TkNetworking {
	public static final Identifier C2S_KEY = TelekinesisMod.id("key");
	/** byte dir (+1 멀리 / -1 가까이) */
	public static final Identifier C2S_SCROLL = TelekinesisMod.id("scroll");
	public static final Identifier S2C_MASTERY = TelekinesisMod.id("mastery");
	public static final Identifier S2C_LINK = TelekinesisMod.id("link");

	public static final byte LINK_NONE = 0;
	public static final byte LINK_HELD = 1;
	public static final byte LINK_THROWN = 2;

	private TkNetworking() {
	}

	public static void registerServerReceivers() {
		ServerPlayNetworking.registerGlobalReceiver(C2S_KEY, (server, player, handler, buf, responseSender) -> {
			boolean pressed = buf.readBoolean();
			boolean sneaking = buf.readBoolean();
			server.execute(() -> {
				if (pressed) TelekinesisManager.onKeyPressed(player);
				else TelekinesisManager.onKeyReleased(player, sneaking);
			});
		});
		ServerPlayNetworking.registerGlobalReceiver(C2S_SCROLL, (server, player, handler, buf, responseSender) -> {
			int dir = buf.readByte() > 0 ? 1 : -1;
			server.execute(() -> TelekinesisManager.onScroll(player, dir));
		});
	}

	public static void sendMastery(ServerPlayerEntity player, MasteryData data, @Nullable CoreTier core) {
		PacketByteBuf buf = PacketByteBufs.create();
		buf.writeVarInt(data.xp());
		buf.writeFloat(data.strain);
		TelekinesisBalance.LevelStats st = data.stats();
		buf.writeVarInt(st.maxStrain());
		buf.writeVarInt(data.overloadTicks);
		buf.writeByte(core == null ? -1 : core.ordinal());
		ServerPlayNetworking.send(player, S2C_MASTERY, buf);
	}

	/** 대상 엔티티를 보고 있는 모든 플레이어 + 시전자 + 대상 본인에게 링크 상태를 알린다. */
	public static void sendLink(Entity target, @Nullable ServerPlayerEntity owner, byte state) {
		Set<ServerPlayerEntity> to = new LinkedHashSet<>(PlayerLookup.tracking(target));
		if (owner != null) to.add(owner);
		if (target instanceof ServerPlayerEntity sp) to.add(sp);
		for (ServerPlayerEntity p : to) {
			PacketByteBuf buf = PacketByteBufs.create();
			buf.writeVarInt(target.getId());
			buf.writeVarInt(owner == null ? -1 : owner.getId());
			buf.writeByte(state);
			ServerPlayNetworking.send(p, S2C_LINK, buf);
		}
	}
}
