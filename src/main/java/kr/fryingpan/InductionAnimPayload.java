package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 인덕션 모션을 한다" */
public record InductionAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<InductionAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("induction_anim"));
	public static final PacketCodec<RegistryByteBuf, InductionAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, InductionAnimPayload::entityId,
			PacketCodecs.VAR_INT, InductionAnimPayload::anim,
			InductionAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
