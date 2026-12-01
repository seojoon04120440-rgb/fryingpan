package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: "좌클릭 (사슬 채찍)" */
public record MeatHookSwingPayload() implements CustomPayload {
	public static final MeatHookSwingPayload INSTANCE = new MeatHookSwingPayload();
	public static final CustomPayload.Id<MeatHookSwingPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("hook_swing"));
	public static final PacketCodec<RegistryByteBuf, MeatHookSwingPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
