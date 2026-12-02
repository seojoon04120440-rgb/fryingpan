package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (톱니 빵칼 롱 스윕)" */
public record BreadSwingPayload() implements CustomPayload {
	public static final BreadSwingPayload INSTANCE = new BreadSwingPayload();
	public static final CustomPayload.Id<BreadSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("bread_swing"));
	public static final PacketCodec<RegistryByteBuf, BreadSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
