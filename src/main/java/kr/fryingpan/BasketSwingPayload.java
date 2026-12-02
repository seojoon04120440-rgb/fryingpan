package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (튀김 바스켓 건져 올리기)" */
public record BasketSwingPayload() implements CustomPayload {
	public static final BasketSwingPayload INSTANCE = new BasketSwingPayload();
	public static final CustomPayload.Id<BasketSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("basket_swing"));
	public static final PacketCodec<RegistryByteBuf, BasketSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
