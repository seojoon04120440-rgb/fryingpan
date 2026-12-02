package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: 만찬의 수확자 모션 */
public record TwinAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<TwinAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("twin_anim"));
	public static final PacketCodec<RegistryByteBuf, TwinAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, TwinAnimPayload::entityId,
			PacketCodecs.VAR_INT, TwinAnimPayload::anim,
			TwinAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
