package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 모션을 한다" */
public record BreadAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<BreadAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("bread_anim"));
	public static final PacketCodec<RegistryByteBuf, BreadAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, BreadAnimPayload::entityId,
			PacketCodecs.VAR_INT, BreadAnimPayload::anim,
			BreadAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
