package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 압력 게이지 */
public record PressureStatePayload(int stacks, int max) implements CustomPayload {
	public static final CustomPayload.Id<PressureStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("pressure_state"));
	public static final PacketCodec<RegistryByteBuf, PressureStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, PressureStatePayload::stacks,
			PacketCodecs.VAR_INT, PressureStatePayload::max,
			PressureStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
