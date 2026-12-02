package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 치즈 그레이터 모션을 한다" */
public record GraterAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<GraterAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("grater_anim"));
	public static final PacketCodec<RegistryByteBuf, GraterAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, GraterAnimPayload::entityId,
			PacketCodecs.VAR_INT, GraterAnimPayload::anim,
			GraterAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
