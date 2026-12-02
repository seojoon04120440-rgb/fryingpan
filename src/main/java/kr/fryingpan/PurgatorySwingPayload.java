package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (와플 아이언 후려치기)" */
public record PurgatorySwingPayload() implements CustomPayload {
	public static final PurgatorySwingPayload INSTANCE = new PurgatorySwingPayload();
	public static final CustomPayload.Id<PurgatorySwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("purgatory_swing"));
	public static final PacketCodec<RegistryByteBuf, PurgatorySwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
