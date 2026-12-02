package kr.fryingpan;

import java.util.List;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 수확 스택, 최대 스택, 풍요의 역전 남은 틱, 스킬 5개·최후의 추수의 남은 재사용 틱 */
public record HarvestStatePayload(int stacks, int max, int inversion, List<Integer> cooldowns) implements CustomPayload {
	public static final CustomPayload.Id<HarvestStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("harvest_state"));
	public static final PacketCodec<RegistryByteBuf, HarvestStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, HarvestStatePayload::stacks,
			PacketCodecs.VAR_INT, HarvestStatePayload::max,
			PacketCodecs.VAR_INT, HarvestStatePayload::inversion,
			PacketCodecs.VAR_INT.collect(PacketCodecs.toList()), HarvestStatePayload::cooldowns,
			HarvestStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
