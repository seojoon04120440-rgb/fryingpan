package kr.fryingpan;

import java.util.List;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/**
 * 서버 → 본인: 저주인형 화면 표시.
 * target 은 결속 대상의 번호(없으면 -1), cooldowns 는 압정 5종·피니시·레조넌스의 남은 틱.
 */
public record HexStatePayload(int target, int stacks, int pins, List<Integer> cooldowns) implements CustomPayload {
	public static final CustomPayload.Id<HexStatePayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hex_doll_state"));
	public static final PacketCodec<RegistryByteBuf, HexStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, HexStatePayload::target,
			PacketCodecs.VAR_INT, HexStatePayload::stacks,
			PacketCodecs.VAR_INT, HexStatePayload::pins,
			PacketCodecs.VAR_INT.collect(PacketCodecs.toList()), HexStatePayload::cooldowns,
			HexStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
