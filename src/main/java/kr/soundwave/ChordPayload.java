package kr.soundwave;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (파워코드 한 번)" */
public record ChordPayload() implements CustomPayload {
	public static final ChordPayload INSTANCE = new ChordPayload();
	public static final CustomPayload.Id<ChordPayload> ID = new CustomPayload.Id<>(SoundwaveMod.id("chord"));
	public static final PacketCodec<RegistryByteBuf, ChordPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
