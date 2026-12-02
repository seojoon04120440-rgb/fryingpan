package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: 멸망의 모래시계 모션 */
public record HourglassAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<HourglassAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hourglass_anim"));
	public static final PacketCodec<RegistryByteBuf, HourglassAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, HourglassAnimPayload::entityId,
			PacketCodecs.VAR_INT, HourglassAnimPayload::anim,
			HourglassAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
