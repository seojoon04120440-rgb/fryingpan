package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 피자 커터 모션을 한다" */
public record PizzaAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<PizzaAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("pizza_anim"));
	public static final PacketCodec<RegistryByteBuf, PizzaAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, PizzaAnimPayload::entityId,
			PacketCodecs.VAR_INT, PizzaAnimPayload::anim,
			PizzaAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
