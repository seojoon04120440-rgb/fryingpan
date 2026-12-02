package kr.fryingpan;

import java.util.List;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 서버 → 본인: 일식 광휘 스택, 최대 스택, 개기일식 남은 틱, 섬광 강화 남은 틱, 스킬 5개·궁극기의 남은 재사용 틱 */
public record EclipseStatePayload(int stacks, int max, int eclipse, int flash, List<Integer> cooldowns) implements CustomPayload {
	public static final CustomPayload.Id<EclipseStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("eclipse_state"));
	public static final PacketCodec<RegistryByteBuf, EclipseStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, EclipseStatePayload::stacks,
			PacketCodecs.VAR_INT, EclipseStatePayload::max,
			PacketCodecs.VAR_INT, EclipseStatePayload::eclipse,
			PacketCodecs.VAR_INT, EclipseStatePayload::flash,
			PacketCodecs.VAR_INT.collect(PacketCodecs.toList()), EclipseStatePayload::cooldowns,
			EclipseStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
