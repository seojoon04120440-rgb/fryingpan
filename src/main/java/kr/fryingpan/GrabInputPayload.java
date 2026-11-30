package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: 패대기(잡은 쪽의 좌클릭) 또는 발버둥(잡힌 쪽의 점프 키) */
public record GrabInputPayload(int action) implements CustomPayload {
	public static final int SLAM = 0;
	public static final int STRUGGLE = 1;

	public static final CustomPayload.Id<GrabInputPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("grab_input"));
	public static final PacketCodec<RegistryByteBuf, GrabInputPayload> CODEC =
			PacketCodec.tuple(PacketCodecs.VAR_INT, GrabInputPayload::action, GrabInputPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
