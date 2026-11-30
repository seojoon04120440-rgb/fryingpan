package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: 내가 잡고 있는지(1), 잡혀 있는지(2), 아무것도 아닌지(0) */
public record GrabStatePayload(int role, float escape, int ticksLeft, int totalTicks) implements CustomPayload {
	public static final int NONE = 0;
	public static final int HOLDING = 1;
	public static final int HELD = 2;

	public static final CustomPayload.Id<GrabStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("grab_state"));
	public static final PacketCodec<RegistryByteBuf, GrabStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, GrabStatePayload::role,
			PacketCodecs.FLOAT, GrabStatePayload::escape,
			PacketCodecs.VAR_INT, GrabStatePayload::ticksLeft,
			PacketCodecs.VAR_INT, GrabStatePayload::totalTicks,
			GrabStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
