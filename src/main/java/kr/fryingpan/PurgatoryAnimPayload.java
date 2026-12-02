package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: 연옥의 식칼 모션 */
public record PurgatoryAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<PurgatoryAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("purgatory_anim"));
	public static final PacketCodec<RegistryByteBuf, PurgatoryAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, PurgatoryAnimPayload::entityId,
			PacketCodecs.VAR_INT, PurgatoryAnimPayload::anim,
			PurgatoryAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
