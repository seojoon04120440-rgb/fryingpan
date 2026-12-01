package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 축열 단계 */
public record IronWokStatePayload(int heat, int max) implements CustomPayload {
	public static final CustomPayload.Id<IronWokStatePayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("iron_wok_state"));
	public static final PacketCodec<RegistryByteBuf, IronWokStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, IronWokStatePayload::heat,
			PacketCodecs.VAR_INT, IronWokStatePayload::max,
			IronWokStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
