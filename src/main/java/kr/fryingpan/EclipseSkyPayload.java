package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 같은 월드의 모든 플레이어: 하늘의 태양이 개기일식 태양으로 바뀌어 있을 남은 틱 (0 이면 원래 태양)과 태양 크기(100 = 보통) */
public record EclipseSkyPayload(int ticks, int scale) implements CustomPayload {
	public static final CustomPayload.Id<EclipseSkyPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("eclipse_sky"));
	public static final PacketCodec<RegistryByteBuf, EclipseSkyPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, EclipseSkyPayload::ticks,
			PacketCodecs.VAR_INT, EclipseSkyPayload::scale,
			EclipseSkyPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
