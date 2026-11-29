package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 밀대를 휘두른다" (모션 재생용) */
public record SpinPayload(int entityId) implements CustomPayload {
	public static final CustomPayload.Id<SpinPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("spin"));
	public static final PacketCodec<RegistryByteBuf, SpinPayload> CODEC =
			PacketCodec.tuple(PacketCodecs.VAR_INT, SpinPayload::entityId, SpinPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
