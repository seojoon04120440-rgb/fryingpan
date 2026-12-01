package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 주방 가위 모션을 한다" */
public record ShearAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<ShearAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("shear_anim"));
	public static final PacketCodec<RegistryByteBuf, ShearAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, ShearAnimPayload::entityId,
			PacketCodecs.VAR_INT, ShearAnimPayload::anim,
			ShearAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
