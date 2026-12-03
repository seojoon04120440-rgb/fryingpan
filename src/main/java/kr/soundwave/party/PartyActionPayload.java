package kr.soundwave.party;

import java.util.UUID;

import kr.soundwave.SoundwaveMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: 파티 화면의 버튼 (target 은 초대·내보낼 사람 또는 초대한 사람) */
public record PartyActionPayload(int action, UUID target) implements CustomPayload {
	public static final int REQUEST = 0;
	public static final int INVITE = 1;
	public static final int ACCEPT = 2;
	public static final int DECLINE = 3;
	public static final int LEAVE = 4;
	public static final int KICK = 5;
	public static final UUID NONE = new UUID(0L, 0L);

	public static final CustomPayload.Id<PartyActionPayload> ID = new CustomPayload.Id<>(SoundwaveMod.id("party_action"));
	public static final PacketCodec<RegistryByteBuf, PartyActionPayload> CODEC = PacketCodec.of(
			(value, buf) -> {
				buf.writeVarInt(value.action());
				buf.writeUuid(value.target());
			},
			buf -> new PartyActionPayload(buf.readVarInt(), buf.readUuid()));

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
