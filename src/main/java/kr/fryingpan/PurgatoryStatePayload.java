package kr.fryingpan;

import java.util.List;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 담금질 온도와 스킬 5개·심판의 남은 재사용 틱, 화염 담금질이 켜진 남은 틱 */
public record PurgatoryStatePayload(int heat, int ember, List<Integer> cooldowns) implements CustomPayload {
	public static final CustomPayload.Id<PurgatoryStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("purgatory_state"));
	public static final PacketCodec<RegistryByteBuf, PurgatoryStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, PurgatoryStatePayload::heat,
			PacketCodecs.VAR_INT, PurgatoryStatePayload::ember,
			PacketCodecs.VAR_INT.collect(PacketCodecs.toList()), PurgatoryStatePayload::cooldowns,
			PurgatoryStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
