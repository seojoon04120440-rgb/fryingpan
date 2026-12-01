package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 칼집에 남은 칼과 투척 연쇄 */
public record KnifeStatePayload(int knives, int slots, int chain) implements CustomPayload {
	public static final CustomPayload.Id<KnifeStatePayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("knife_state"));
	public static final PacketCodec<RegistryByteBuf, KnifeStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, KnifeStatePayload::knives,
			PacketCodecs.VAR_INT, KnifeStatePayload::slots,
			PacketCodecs.VAR_INT, KnifeStatePayload::chain,
			KnifeStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
