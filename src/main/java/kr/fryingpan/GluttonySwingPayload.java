package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (은식기 사출)" */
public record GluttonySwingPayload() implements CustomPayload {
	public static final GluttonySwingPayload INSTANCE = new GluttonySwingPayload();
	public static final CustomPayload.Id<GluttonySwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("gluttony_swing"));
	public static final PacketCodec<RegistryByteBuf, GluttonySwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
