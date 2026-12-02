package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 전자레인지 캐논 모션을 한다" */
public record MicrowaveAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<MicrowaveAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("microwave_anim"));
	public static final PacketCodec<RegistryByteBuf, MicrowaveAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, MicrowaveAnimPayload::entityId,
			PacketCodecs.VAR_INT, MicrowaveAnimPayload::anim,
			MicrowaveAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
