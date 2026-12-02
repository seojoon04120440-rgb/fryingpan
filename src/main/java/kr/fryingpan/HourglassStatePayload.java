package kr.fryingpan;

import java.util.List;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 조준한 적의 시간 균열, 되감을 수 있는 시간(틱), 가속 남은 틱, 스킬 5개·종말의 남은 재사용 틱 */
public record HourglassStatePayload(int cracks, int history, int haste, List<Integer> cooldowns) implements CustomPayload {
	public static final CustomPayload.Id<HourglassStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hourglass_state"));
	public static final PacketCodec<RegistryByteBuf, HourglassStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, HourglassStatePayload::cracks,
			PacketCodecs.VAR_INT, HourglassStatePayload::history,
			PacketCodecs.VAR_INT, HourglassStatePayload::haste,
			PacketCodecs.VAR_INT.collect(PacketCodecs.toList()), HourglassStatePayload::cooldowns,
			HourglassStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
