package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 냉장고 모션을 한다" */
public record FridgeAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<FridgeAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("refrigerator_anim"));
	public static final PacketCodec<RegistryByteBuf, FridgeAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, FridgeAnimPayload::entityId,
			PacketCodecs.VAR_INT, FridgeAnimPayload::anim,
			FridgeAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
