package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (수확의 대참격)" */
public record HarvestSwingPayload() implements CustomPayload {
	public static final HarvestSwingPayload INSTANCE = new HarvestSwingPayload();
	public static final CustomPayload.Id<HarvestSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("harvest_swing"));
	public static final PacketCodec<RegistryByteBuf, HarvestSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
