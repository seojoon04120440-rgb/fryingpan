package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: 이 플레이어의 집게 모션(뒤집기, 패대기, 던지기)을 재생 */
public record TongsAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final int FLIP = 0;
	public static final int SLAM = 1;
	public static final int THROW = 2;

	public static final CustomPayload.Id<TongsAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("tongs_anim"));
	public static final PacketCodec<RegistryByteBuf, TongsAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, TongsAnimPayload::entityId,
			PacketCodecs.VAR_INT, TongsAnimPayload::anim,
			TongsAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
