package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 국물 양 */
public record LadleStatePayload(int stacks, int max) implements CustomPayload {
	public static final CustomPayload.Id<LadleStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("ladle_state"));
	public static final PacketCodec<RegistryByteBuf, LadleStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, LadleStatePayload::stacks,
			PacketCodecs.VAR_INT, LadleStatePayload::max,
			LadleStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
