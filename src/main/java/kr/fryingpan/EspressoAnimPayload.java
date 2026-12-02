package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 모션을 한다" */
public record EspressoAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<EspressoAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("espresso_anim"));
	public static final PacketCodec<RegistryByteBuf, EspressoAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, EspressoAnimPayload::entityId,
			PacketCodecs.VAR_INT, EspressoAnimPayload::anim,
			EspressoAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
