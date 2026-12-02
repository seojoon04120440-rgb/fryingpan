package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (와플 아이언 후려치기)" */
public record WaffleSwingPayload() implements CustomPayload {
	public static final WaffleSwingPayload INSTANCE = new WaffleSwingPayload();
	public static final CustomPayload.Id<WaffleSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("waffle_swing"));
	public static final PacketCodec<RegistryByteBuf, WaffleSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
