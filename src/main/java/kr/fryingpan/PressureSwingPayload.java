package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (뚜껑 배시)" */
public record PressureSwingPayload() implements CustomPayload {
	public static final PressureSwingPayload INSTANCE = new PressureSwingPayload();
	public static final CustomPayload.Id<PressureSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("pressure_swing"));
	public static final PacketCodec<RegistryByteBuf, PressureSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
