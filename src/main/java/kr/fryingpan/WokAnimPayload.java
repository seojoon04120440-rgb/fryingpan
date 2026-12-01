package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 화구 캐논 모션을 한다" */
public record WokAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<WokAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("wok_anim"));
	public static final PacketCodec<RegistryByteBuf, WokAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, WokAnimPayload::entityId,
			PacketCodecs.VAR_INT, WokAnimPayload::anim,
			WokAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
