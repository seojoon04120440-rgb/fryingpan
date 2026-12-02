package kr.fryingpan;

import java.util.List;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 포식 스택, 날아가지 않은 은식기 수, 방어 결계 남은 틱, 스킬 5개·만찬의 남은 재사용 틱 */
public record GluttonyStatePayload(int stacks, int ready, int aegis, List<Integer> cooldowns) implements CustomPayload {
	public static final CustomPayload.Id<GluttonyStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("gluttony_state"));
	public static final PacketCodec<RegistryByteBuf, GluttonyStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, GluttonyStatePayload::stacks,
			PacketCodecs.VAR_INT, GluttonyStatePayload::ready,
			PacketCodecs.VAR_INT, GluttonyStatePayload::aegis,
			PacketCodecs.VAR_INT.collect(PacketCodecs.toList()), GluttonyStatePayload::cooldowns,
			GluttonyStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
