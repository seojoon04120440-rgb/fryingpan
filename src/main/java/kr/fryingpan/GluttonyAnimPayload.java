package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: 포식의 은식기 모션 */
public record GluttonyAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<GluttonyAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("gluttony_anim"));
	public static final PacketCodec<RegistryByteBuf, GluttonyAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, GluttonyAnimPayload::entityId,
			PacketCodecs.VAR_INT, GluttonyAnimPayload::anim,
			GluttonyAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
