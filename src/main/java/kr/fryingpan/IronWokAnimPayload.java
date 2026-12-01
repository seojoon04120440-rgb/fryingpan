package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 무쇠 웍 모션을 한다" */
public record IronWokAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<IronWokAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("iron_wok_anim"));
	public static final PacketCodec<RegistryByteBuf, IronWokAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, IronWokAnimPayload::entityId,
			PacketCodecs.VAR_INT, IronWokAnimPayload::anim,
			IronWokAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
