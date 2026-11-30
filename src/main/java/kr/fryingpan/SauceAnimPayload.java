package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 소스통 모션을 한다" */
public record SauceAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<SauceAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("sauce_anim"));
	public static final PacketCodec<RegistryByteBuf, SauceAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, SauceAnimPayload::entityId,
			PacketCodecs.VAR_INT, SauceAnimPayload::anim,
			SauceAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
