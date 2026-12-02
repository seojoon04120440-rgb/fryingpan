package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 모션을 한다" */
public record SkewerAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<SkewerAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("skewer_anim"));
	public static final PacketCodec<RegistryByteBuf, SkewerAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, SkewerAnimPayload::entityId,
			PacketCodecs.VAR_INT, SkewerAnimPayload::anim,
			SkewerAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
