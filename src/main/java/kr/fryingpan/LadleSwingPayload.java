package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (국자 후려치기)" */
public record LadleSwingPayload() implements CustomPayload {
	public static final LadleSwingPayload INSTANCE = new LadleSwingPayload();
	public static final CustomPayload.Id<LadleSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("ladle_swing"));
	public static final PacketCodec<RegistryByteBuf, LadleSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
