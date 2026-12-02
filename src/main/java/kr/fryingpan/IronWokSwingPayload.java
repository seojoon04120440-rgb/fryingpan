package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (퍼 올리기 강타)" */
public record IronWokSwingPayload() implements CustomPayload {
	public static final IronWokSwingPayload INSTANCE = new IronWokSwingPayload();
	public static final CustomPayload.Id<IronWokSwingPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("iron_wok_swing"));
	public static final PacketCodec<RegistryByteBuf, IronWokSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
