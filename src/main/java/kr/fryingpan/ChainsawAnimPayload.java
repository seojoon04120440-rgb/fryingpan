package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 전기톱 모션을 한다" */
public record ChainsawAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<ChainsawAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("chainsaw_anim"));
	public static final PacketCodec<RegistryByteBuf, ChainsawAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, ChainsawAnimPayload::entityId,
			PacketCodecs.VAR_INT, ChainsawAnimPayload::anim,
			ChainsawAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
