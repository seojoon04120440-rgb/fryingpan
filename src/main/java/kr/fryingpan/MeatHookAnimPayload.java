package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: "이 플레이어가 사슬 갈고리 모션을 한다" */
public record MeatHookAnimPayload(int entityId, int anim) implements CustomPayload {
	public static final CustomPayload.Id<MeatHookAnimPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hook_anim"));
	public static final PacketCodec<RegistryByteBuf, MeatHookAnimPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, MeatHookAnimPayload::entityId,
			PacketCodecs.VAR_INT, MeatHookAnimPayload::anim,
			MeatHookAnimPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
