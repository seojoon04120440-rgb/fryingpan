package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 펄스 샷" */
public record MicrowaveShotPayload() implements CustomPayload {
	public static final MicrowaveShotPayload INSTANCE = new MicrowaveShotPayload();
	public static final CustomPayload.Id<MicrowaveShotPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("microwave_shot"));
	public static final PacketCodec<RegistryByteBuf, MicrowaveShotPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
