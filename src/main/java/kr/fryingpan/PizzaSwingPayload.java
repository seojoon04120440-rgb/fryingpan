package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (찌르기·긁어베기)" */
public record PizzaSwingPayload() implements CustomPayload {
	public static final PizzaSwingPayload INSTANCE = new PizzaSwingPayload();
	public static final CustomPayload.Id<PizzaSwingPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("pizza_swing"));
	public static final PacketCodec<RegistryByteBuf, PizzaSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
