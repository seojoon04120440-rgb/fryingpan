package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 나이프 블록 모션을 한다" */
public record KnifeAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<KnifeAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("knife_anim"));
	public static final PacketCodec<RegistryByteBuf, KnifeAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, KnifeAnimPayload::entityId,
			PacketCodecs.VAR_INT, KnifeAnimPayload::anim,
			KnifeAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
