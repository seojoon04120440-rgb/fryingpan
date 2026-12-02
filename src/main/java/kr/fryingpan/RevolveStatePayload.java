package kr.fryingpan;

import java.util.List;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 교차 스택, 최대 스택, 무아의 연회 남은 틱, 스킬 5개·종막의 카빙의 남은 재사용 틱 */
public record RevolveStatePayload(int stacks, int max, int trance, List<Integer> cooldowns) implements CustomPayload {
	public static final CustomPayload.Id<RevolveStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("revolve_state"));
	public static final PacketCodec<RegistryByteBuf, RevolveStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, RevolveStatePayload::stacks,
			PacketCodecs.VAR_INT, RevolveStatePayload::max,
			PacketCodecs.VAR_INT, RevolveStatePayload::trance,
			PacketCodecs.VAR_INT.collect(PacketCodecs.toList()), RevolveStatePayload::cooldowns,
			RevolveStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
