package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 휠 가속 중첩 */
public record WheelStatePayload(int stacks, int max) implements CustomPayload {
	public static final CustomPayload.Id<WheelStatePayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("wheel_state"));
	public static final PacketCodec<RegistryByteBuf, WheelStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, WheelStatePayload::stacks,
			PacketCodecs.VAR_INT, WheelStatePayload::max,
			WheelStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
