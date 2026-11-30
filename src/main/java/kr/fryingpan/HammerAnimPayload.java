package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 육망치 모션을 한다" */
public record HammerAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<HammerAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hammer_anim"));
	public static final PacketCodec<RegistryByteBuf, HammerAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, HammerAnimPayload::entityId,
			PacketCodecs.VAR_INT, HammerAnimPayload::anim,
			HammerAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
