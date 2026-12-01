package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/**
 * 서버 → 클라이언트: 주인의 손에서 뻗은 사슬 하나. targetId 가 있으면 그 생물에, 없으면 (x, y, z) 에 이어진다.
 * life 틱 동안 새 소식이 없으면 사라지고, 0 이면 바로 지운다.
 */
public record MeatHookChainPayload(int ownerId, int slot, int targetId, double x, double y, double z, int life,
		boolean red) implements CustomPayload {
	public static final CustomPayload.Id<MeatHookChainPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hook_chain"));
	public static final PacketCodec<RegistryByteBuf, MeatHookChainPayload> CODEC = PacketCodec.of(
			(payload, buf) -> {
				buf.writeVarInt(payload.ownerId);
				buf.writeVarInt(payload.slot);
				buf.writeInt(payload.targetId);
				buf.writeDouble(payload.x);
				buf.writeDouble(payload.y);
				buf.writeDouble(payload.z);
				buf.writeVarInt(payload.life);
				buf.writeBoolean(payload.red);
			},
			buf -> new MeatHookChainPayload(buf.readVarInt(), buf.readVarInt(), buf.readInt(), buf.readDouble(),
					buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readBoolean()));

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
