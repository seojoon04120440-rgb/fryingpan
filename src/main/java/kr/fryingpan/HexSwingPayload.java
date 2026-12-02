package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (헥스 링크 스트라이크)" */
public record HexSwingPayload() implements CustomPayload {
	public static final HexSwingPayload INSTANCE = new HexSwingPayload();
	public static final CustomPayload.Id<HexSwingPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hex_doll_swing"));
	public static final PacketCodec<RegistryByteBuf, HexSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
