package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: 케첩 발사 */
public record KetchupPayload() implements CustomPayload {
	public static final KetchupPayload INSTANCE = new KetchupPayload();
	public static final CustomPayload.Id<KetchupPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("ketchup"));
	public static final PacketCodec<RegistryByteBuf, KetchupPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
