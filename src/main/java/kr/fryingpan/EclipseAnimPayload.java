package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: 백식의 해체도 모션 */
public record EclipseAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<EclipseAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("eclipse_anim"));
	public static final PacketCodec<RegistryByteBuf, EclipseAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, EclipseAnimPayload::entityId,
			PacketCodecs.VAR_INT, EclipseAnimPayload::anim,
			EclipseAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
