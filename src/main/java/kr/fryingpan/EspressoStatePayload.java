package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 카페인 수치 */
public record EspressoStatePayload(int stacks, int max) implements CustomPayload {
	public static final CustomPayload.Id<EspressoStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("espresso_state"));
	public static final PacketCodec<RegistryByteBuf, EspressoStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, EspressoStatePayload::stacks,
			PacketCodecs.VAR_INT, EspressoStatePayload::max,
			EspressoStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
