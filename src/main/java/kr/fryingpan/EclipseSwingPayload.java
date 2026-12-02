package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (백식 발도 일섬)" */
public record EclipseSwingPayload() implements CustomPayload {
	public static final EclipseSwingPayload INSTANCE = new EclipseSwingPayload();
	public static final CustomPayload.Id<EclipseSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("eclipse_swing"));
	public static final PacketCodec<RegistryByteBuf, EclipseSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
