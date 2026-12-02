package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: 만찬의 수확자 모션 */
public record HarvestAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<HarvestAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("harvest_anim"));
	public static final PacketCodec<RegistryByteBuf, HarvestAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, HarvestAnimPayload::entityId,
			PacketCodecs.VAR_INT, HarvestAnimPayload::anim,
			HarvestAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
