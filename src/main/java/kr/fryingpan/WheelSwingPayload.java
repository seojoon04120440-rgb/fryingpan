package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (찌르기·긁어베기)" */
public record WheelSwingPayload() implements CustomPayload {
	public static final WheelSwingPayload INSTANCE = new WheelSwingPayload();
	public static final CustomPayload.Id<WheelSwingPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("wheel_swing"));
	public static final PacketCodec<RegistryByteBuf, WheelSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
