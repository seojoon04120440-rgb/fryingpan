package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 가위질" */
public record ShearSnipPayload() implements CustomPayload {
	public static final ShearSnipPayload INSTANCE = new ShearSnipPayload();
	public static final CustomPayload.Id<ShearSnipPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("shear_snip"));
	public static final PacketCodec<RegistryByteBuf, ShearSnipPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
