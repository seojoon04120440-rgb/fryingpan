package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (방패 자세라면 실드 배시)" */
public record GraterSwingPayload() implements CustomPayload {
	public static final GraterSwingPayload INSTANCE = new GraterSwingPayload();
	public static final CustomPayload.Id<GraterSwingPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("grater_swing"));
	public static final PacketCodec<RegistryByteBuf, GraterSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
