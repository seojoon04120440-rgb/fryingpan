package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (꼬챙이 찌르기)" */
public record SkewerSwingPayload() implements CustomPayload {
	public static final SkewerSwingPayload INSTANCE = new SkewerSwingPayload();
	public static final CustomPayload.Id<SkewerSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("skewer_swing"));
	public static final PacketCodec<RegistryByteBuf, SkewerSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
