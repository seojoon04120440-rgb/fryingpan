package kr.soundwave;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 이 동작을 연주한다" (GuitarAnim 번호) */
public record GuitarAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<GuitarAnimPayload> ID = new CustomPayload.Id<>(SoundwaveMod.id("anim"));
	public static final PacketCodec<RegistryByteBuf, GuitarAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, GuitarAnimPayload::entityId,
			PacketCodecs.VAR_INT, GuitarAnimPayload::anim,
			GuitarAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
