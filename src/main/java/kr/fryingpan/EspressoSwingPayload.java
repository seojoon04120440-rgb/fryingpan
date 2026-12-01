package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (에스프레소 샷)" */
public record EspressoSwingPayload() implements CustomPayload {
	public static final EspressoSwingPayload INSTANCE = new EspressoSwingPayload();
	public static final CustomPayload.Id<EspressoSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("espresso_swing"));
	public static final PacketCodec<RegistryByteBuf, EspressoSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
