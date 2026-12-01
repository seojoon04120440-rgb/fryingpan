package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: (x, z) 방향으로 ticks 틱 동안 돌진. ticks 가 0 이면 멈춘다. */
public record ChainsawDashPayload(int ticks, double x, double z) implements CustomPayload {
	public static final CustomPayload.Id<ChainsawDashPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("chainsaw_dash"));
	public static final PacketCodec<RegistryByteBuf, ChainsawDashPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, ChainsawDashPayload::ticks,
			PacketCodecs.DOUBLE, ChainsawDashPayload::x,
			PacketCodecs.DOUBLE, ChainsawDashPayload::z,
			ChainsawDashPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
