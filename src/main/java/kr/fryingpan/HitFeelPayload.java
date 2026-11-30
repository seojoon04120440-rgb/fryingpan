package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: 타격감을 위한 화면 흔들림 세기 */
public record HitFeelPayload(float strength) implements CustomPayload {
	public static final CustomPayload.Id<HitFeelPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hit_feel"));
	public static final PacketCodec<RegistryByteBuf, HitFeelPayload> CODEC =
			PacketCodec.tuple(PacketCodecs.FLOAT, HitFeelPayload::strength, HitFeelPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
