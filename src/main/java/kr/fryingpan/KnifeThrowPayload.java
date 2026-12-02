package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (식칼 던지기)" */
public record KnifeThrowPayload() implements CustomPayload {
	public static final KnifeThrowPayload INSTANCE = new KnifeThrowPayload();
	public static final CustomPayload.Id<KnifeThrowPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("knife_throw"));
	public static final PacketCodec<RegistryByteBuf, KnifeThrowPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
