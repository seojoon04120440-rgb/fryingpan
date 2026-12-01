package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 쏜 사람: "갈고리가 박힌 (x, y, z) 로 날아가라". active 가 false 면 그만둔다. */
public record MeatHookReelPayload(boolean active, double x, double y, double z) implements CustomPayload {
	public static final CustomPayload.Id<MeatHookReelPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hook_reel"));
	public static final PacketCodec<RegistryByteBuf, MeatHookReelPayload> CODEC = PacketCodec.of(
			(payload, buf) -> {
				buf.writeBoolean(payload.active);
				buf.writeDouble(payload.x);
				buf.writeDouble(payload.y);
				buf.writeDouble(payload.z);
			},
			buf -> new MeatHookReelPayload(buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble()));

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
