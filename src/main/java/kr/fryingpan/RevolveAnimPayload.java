package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: 만찬의 수확자 모션 */
public record RevolveAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<RevolveAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("revolve_anim"));
	public static final PacketCodec<RegistryByteBuf, RevolveAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, RevolveAnimPayload::entityId,
			PacketCodecs.VAR_INT, RevolveAnimPayload::anim,
			RevolveAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
