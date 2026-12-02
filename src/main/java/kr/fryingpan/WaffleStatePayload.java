package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 반죽 양 */
public record WaffleStatePayload(int stacks, int max) implements CustomPayload {
	public static final CustomPayload.Id<WaffleStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("waffle_state"));
	public static final PacketCodec<RegistryByteBuf, WaffleStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, WaffleStatePayload::stacks,
			PacketCodecs.VAR_INT, WaffleStatePayload::max,
			WaffleStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
