package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "콤보의 몇 번째 칼질을 했다" (0, 1, 2) */
public record CleaverSwingPayload(int step) implements CustomPayload {
	public static final CustomPayload.Id<CleaverSwingPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("cleaver_swing"));
	public static final PacketCodec<RegistryByteBuf, CleaverSwingPayload> CODEC =
			PacketCodec.tuple(PacketCodecs.VAR_INT, CleaverSwingPayload::step, CleaverSwingPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
