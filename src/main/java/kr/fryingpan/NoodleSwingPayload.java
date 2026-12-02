package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (에스프레소 샷)" */
public record NoodleSwingPayload() implements CustomPayload {
	public static final NoodleSwingPayload INSTANCE = new NoodleSwingPayload();
	public static final CustomPayload.Id<NoodleSwingPayload> ID =
			new CustomPayload.Id<>(FryingPanMod.id("noodle_swing"));
	public static final PacketCodec<RegistryByteBuf, NoodleSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
