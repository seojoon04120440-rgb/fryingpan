package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: 저주인형 전용 키 (HexSkills.EYE ~ FINISH) */
public record HexSkillPayload(int skill) implements CustomPayload {
	public static final CustomPayload.Id<HexSkillPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hex_doll_skill"));
	public static final PacketCodec<RegistryByteBuf, HexSkillPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, HexSkillPayload::skill,
			HexSkillPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
