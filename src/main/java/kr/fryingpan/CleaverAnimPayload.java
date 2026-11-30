package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 중식도 모션을 한다" */
public record CleaverAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<CleaverAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("cleaver_anim"));
	public static final PacketCodec<RegistryByteBuf, CleaverAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, CleaverAnimPayload::entityId,
			PacketCodecs.VAR_INT, CleaverAnimPayload::anim,
			CleaverAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
