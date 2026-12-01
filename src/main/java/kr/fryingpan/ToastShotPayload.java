package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: 토스트 발사 */
public record ToastShotPayload() implements CustomPayload {
	public static final ToastShotPayload INSTANCE = new ToastShotPayload();
	public static final CustomPayload.Id<ToastShotPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("toast_shot"));
	public static final PacketCodec<RegistryByteBuf, ToastShotPayload> CODEC = PacketCodec.unit(INSTANCE);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
