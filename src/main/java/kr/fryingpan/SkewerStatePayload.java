package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 그릴 열기 */
public record SkewerStatePayload(int heat, int max) implements CustomPayload {
	public static final CustomPayload.Id<SkewerStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("skewer_state"));
	public static final PacketCodec<RegistryByteBuf, SkewerStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, SkewerStatePayload::heat,
			PacketCodecs.VAR_INT, SkewerStatePayload::max,
			SkewerStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
