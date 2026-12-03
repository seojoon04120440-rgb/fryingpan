package kr.soundwave;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "궁극기 키 (오버드라이브 솔로)" */
public record SoloPayload() implements CustomPayload {
	public static final SoloPayload INSTANCE = new SoloPayload();
	public static final CustomPayload.Id<SoloPayload> ID = new CustomPayload.Id<>(SoundwaveMod.id("solo"));
	public static final PacketCodec<RegistryByteBuf, SoloPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
