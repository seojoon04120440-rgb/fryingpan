package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (문짝 강타)" */
public record FridgeSwingPayload() implements CustomPayload {
	public static final FridgeSwingPayload INSTANCE = new FridgeSwingPayload();
	public static final CustomPayload.Id<FridgeSwingPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("refrigerator_swing"));
	public static final PacketCodec<RegistryByteBuf, FridgeSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
