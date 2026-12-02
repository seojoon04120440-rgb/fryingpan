package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (수확의 대참격)" */
public record TwinSwingPayload() implements CustomPayload {
	public static final TwinSwingPayload INSTANCE = new TwinSwingPayload();
	public static final CustomPayload.Id<TwinSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("twin_swing"));
	public static final PacketCodec<RegistryByteBuf, TwinSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
