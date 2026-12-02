package kr.fryingpan;

import java.util.List;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 교차 스택, 최대 스택, 무아의 연회 남은 틱, 스킬 5개·종막의 카빙의 남은 재사용 틱 */
public record TwinStatePayload(int stacks, int max, int trance, List<Integer> cooldowns) implements CustomPayload {
	public static final CustomPayload.Id<TwinStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("twin_state"));
	public static final PacketCodec<RegistryByteBuf, TwinStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, TwinStatePayload::stacks,
			PacketCodecs.VAR_INT, TwinStatePayload::max,
			PacketCodecs.VAR_INT, TwinStatePayload::trance,
			PacketCodecs.VAR_INT.collect(PacketCodecs.toList()), TwinStatePayload::cooldowns,
			TwinStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
