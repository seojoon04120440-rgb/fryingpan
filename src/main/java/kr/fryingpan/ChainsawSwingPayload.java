package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (헤비 슬래시)" */
public record ChainsawSwingPayload() implements CustomPayload {
	public static final ChainsawSwingPayload INSTANCE = new ChainsawSwingPayload();
	public static final CustomPayload.Id<ChainsawSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("chainsaw_swing"));
	public static final PacketCodec<RegistryByteBuf, ChainsawSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
