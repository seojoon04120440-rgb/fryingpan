package kr.soundwave;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "드럼 의자에서 점프 (세트를 바로 거둔다)" */
public record DrumRetractPayload() implements CustomPayload {
	public static final DrumRetractPayload INSTANCE = new DrumRetractPayload();
	public static final CustomPayload.Id<DrumRetractPayload> ID = new CustomPayload.Id<>(SoundwaveMod.id("drum_retract"));
	public static final PacketCodec<RegistryByteBuf, DrumRetractPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
