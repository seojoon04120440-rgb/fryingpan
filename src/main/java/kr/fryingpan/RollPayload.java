package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "밀대를 들고 좌클릭했다" */
public record RollPayload() implements CustomPayload {
	public static final RollPayload INSTANCE = new RollPayload();
	public static final CustomPayload.Id<RollPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("roll"));
	public static final PacketCodec<RegistryByteBuf, RollPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
