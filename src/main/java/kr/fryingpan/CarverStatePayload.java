package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 예리함과 연마 */
public record CarverStatePayload(int edge, int crits) implements CustomPayload {
	public static final CustomPayload.Id<CarverStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("carver_state"));
	public static final PacketCodec<RegistryByteBuf, CarverStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, CarverStatePayload::edge,
			PacketCodecs.VAR_INT, CarverStatePayload::crits,
			CarverStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
