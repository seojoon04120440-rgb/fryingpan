package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 피자 커터 휠 모션을 한다" */
public record WheelAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<WheelAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("wheel_anim"));
	public static final PacketCodec<RegistryByteBuf, WheelAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, WheelAnimPayload::entityId,
			PacketCodecs.VAR_INT, WheelAnimPayload::anim,
			WheelAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
