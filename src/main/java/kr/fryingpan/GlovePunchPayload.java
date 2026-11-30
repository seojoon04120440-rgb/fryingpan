package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "콤보의 몇 번째 주먹을 냈다" (0, 1, 2) */
public record GlovePunchPayload(int step) implements CustomPayload {
	public static final CustomPayload.Id<GlovePunchPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("glove_punch"));
	public static final PacketCodec<RegistryByteBuf, GlovePunchPayload> CODEC =
			PacketCodec.tuple(PacketCodecs.VAR_INT, GlovePunchPayload::step, GlovePunchPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
