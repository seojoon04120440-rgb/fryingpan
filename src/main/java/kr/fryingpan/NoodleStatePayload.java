package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 밀가루 수치 */
public record NoodleStatePayload(int stacks, int max) implements CustomPayload {
	public static final CustomPayload.Id<NoodleStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("noodle_state"));
	public static final PacketCodec<RegistryByteBuf, NoodleStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, NoodleStatePayload::stacks,
			PacketCodecs.VAR_INT, NoodleStatePayload::max,
			NoodleStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
