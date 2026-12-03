package kr.soundwave;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "자세히 보기 키 (둘러보기 → 튜닝 → 한 번 치기)" */
public record InspectPayload() implements CustomPayload {
	public static final InspectPayload INSTANCE = new InspectPayload();
	public static final CustomPayload.Id<InspectPayload> ID = new CustomPayload.Id<>(SoundwaveMod.id("inspect"));
	public static final PacketCodec<RegistryByteBuf, InspectPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
