package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (수확의 대참격)" */
public record RevolveSwingPayload() implements CustomPayload {
	public static final RevolveSwingPayload INSTANCE = new RevolveSwingPayload();
	public static final CustomPayload.Id<RevolveSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("revolve_swing"));
	public static final PacketCodec<RegistryByteBuf, RevolveSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
