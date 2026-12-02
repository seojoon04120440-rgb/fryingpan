package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 저주인형 모션을 한다" */
public record HexDollAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<HexDollAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hex_doll_anim"));
	public static final PacketCodec<RegistryByteBuf, HexDollAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, HexDollAnimPayload::entityId,
			PacketCodecs.VAR_INT, HexDollAnimPayload::anim,
			HexDollAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
