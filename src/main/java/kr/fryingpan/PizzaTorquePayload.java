package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 회전 토크 */
public record PizzaTorquePayload(int torque, int max) implements CustomPayload {
	public static final CustomPayload.Id<PizzaTorquePayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("pizza_torque"));
	public static final PacketCodec<RegistryByteBuf, PizzaTorquePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, PizzaTorquePayload::torque,
			PacketCodecs.VAR_INT, PizzaTorquePayload::max,
			PizzaTorquePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
