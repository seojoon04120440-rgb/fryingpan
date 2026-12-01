package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (화구 후려치기)" */
public record WokSwingPayload() implements CustomPayload {
	public static final WokSwingPayload INSTANCE = new WokSwingPayload();
	public static final CustomPayload.Id<WokSwingPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("wok_swing"));
	public static final PacketCodec<RegistryByteBuf, WokSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
