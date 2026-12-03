package kr.soundwave;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "공연 모드 / 전투 모드 바꾸기" */
public record ModePayload() implements CustomPayload {
	public static final ModePayload INSTANCE = new ModePayload();
	public static final CustomPayload.Id<ModePayload> ID = new CustomPayload.Id<>(SoundwaveMod.id("mode"));
	public static final PacketCodec<RegistryByteBuf, ModePayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
