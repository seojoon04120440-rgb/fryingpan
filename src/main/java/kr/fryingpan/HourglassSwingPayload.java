package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (크로노 스트라이크)" */
public record HourglassSwingPayload() implements CustomPayload {
	public static final HourglassSwingPayload INSTANCE = new HourglassSwingPayload();
	public static final CustomPayload.Id<HourglassSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("hourglass_swing"));
	public static final PacketCodec<RegistryByteBuf, HourglassSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
