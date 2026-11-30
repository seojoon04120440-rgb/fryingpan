package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "몇 번째 망치질을 했다" (0 내려찍기, 1 올려치기) */
public record HammerSwingPayload(int step) implements CustomPayload {
	public static final CustomPayload.Id<HammerSwingPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hammer_swing"));
	public static final PacketCodec<RegistryByteBuf, HammerSwingPayload> CODEC =
			PacketCodec.tuple(PacketCodecs.VAR_INT, HammerSwingPayload::step, HammerSwingPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
