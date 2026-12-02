package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 기름 열기 */
public record BasketStatePayload(int stacks, int max) implements CustomPayload {
	public static final CustomPayload.Id<BasketStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("basket_state"));
	public static final PacketCodec<RegistryByteBuf, BasketStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, BasketStatePayload::stacks,
			PacketCodecs.VAR_INT, BasketStatePayload::max,
			BasketStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
