package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 모션을 한다" */
public record WaffleAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<WaffleAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("waffle_anim"));
	public static final PacketCodec<RegistryByteBuf, WaffleAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, WaffleAnimPayload::entityId,
			PacketCodecs.VAR_INT, WaffleAnimPayload::anim,
			WaffleAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
