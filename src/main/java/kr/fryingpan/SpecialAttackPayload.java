package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "특수공격 키를 눌렀다" */
public record SpecialAttackPayload() implements CustomPayload {
	public static final SpecialAttackPayload INSTANCE = new SpecialAttackPayload();
	public static final CustomPayload.Id<SpecialAttackPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("special_attack"));
	public static final PacketCodec<RegistryByteBuf, SpecialAttackPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
