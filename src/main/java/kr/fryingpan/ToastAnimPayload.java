package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 토스터기 모션을 한다" */
public record ToastAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<ToastAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("toast_anim"));
	public static final PacketCodec<RegistryByteBuf, ToastAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, ToastAnimPayload::entityId,
			PacketCodecs.VAR_INT, ToastAnimPayload::anim,
			ToastAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
