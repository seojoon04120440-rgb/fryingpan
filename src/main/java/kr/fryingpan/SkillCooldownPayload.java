package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 클라이언트: 무기(아이템 번호)의 F 특수공격 쿨타임. item 이 -1 이면 모두 지운다. */
public record SkillCooldownPayload(int item, int remaining, int total) implements CustomPayload {
	public static final SkillCooldownPayload CLEAR = new SkillCooldownPayload(-1, 0, 0);
	public static final CustomPayload.Id<SkillCooldownPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("skill_cooldown"));
	public static final PacketCodec<RegistryByteBuf, SkillCooldownPayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, SkillCooldownPayload::item,
			PacketCodecs.VAR_INT, SkillCooldownPayload::remaining,
			PacketCodecs.VAR_INT, SkillCooldownPayload::total,
			SkillCooldownPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
