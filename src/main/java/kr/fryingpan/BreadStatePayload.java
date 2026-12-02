package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 화면에 보여 줄 확정 치명타 수 */
public record BreadStatePayload(int crits) implements CustomPayload {
	public static final CustomPayload.Id<BreadStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("bread_state"));
	public static final PacketCodec<RegistryByteBuf, BreadStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, BreadStatePayload::crits,
			BreadStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
