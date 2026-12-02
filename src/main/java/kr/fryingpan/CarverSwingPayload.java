package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (카빙 나이프 교차 베기)" */
public record CarverSwingPayload() implements CustomPayload {
	public static final CarverSwingPayload INSTANCE = new CarverSwingPayload();
	public static final CustomPayload.Id<CarverSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("carver_swing"));
	public static final PacketCodec<RegistryByteBuf, CarverSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
