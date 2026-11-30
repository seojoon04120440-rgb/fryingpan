package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 장갑 모션을 한다" */
public record GloveAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<GloveAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("glove_anim"));
	public static final PacketCodec<RegistryByteBuf, GloveAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, GloveAnimPayload::entityId,
			PacketCodecs.VAR_INT, GloveAnimPayload::anim,
			GloveAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
