package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: 이 플레이어가 특수 동작({@link KitchenMotion})을 시작했다. */
public record KitchenMotionPayload(int entityId, int motion) implements CustomPayload {
	public static final CustomPayload.Id<KitchenMotionPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("kitchen_motion"));
	public static final PacketCodec<RegistryByteBuf, KitchenMotionPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, KitchenMotionPayload::entityId,
			PacketCodecs.VAR_INT, KitchenMotionPayload::motion,
			KitchenMotionPayload::new);

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}
