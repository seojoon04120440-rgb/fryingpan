package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 모터 RPM 중첩 */
public record ChainsawStatePayload(int stacks, int max) implements CustomPayload {
	public static final CustomPayload.Id<ChainsawStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("chainsaw_state"));
	public static final PacketCodec<RegistryByteBuf, ChainsawStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, ChainsawStatePayload::stacks,
			PacketCodecs.VAR_INT, ChainsawStatePayload::max,
			ChainsawStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
