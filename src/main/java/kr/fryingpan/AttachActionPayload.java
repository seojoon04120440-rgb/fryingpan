package kr.fryingpan;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** 클라이언트 → 서버: 부착 화면에서 칸을 눌렀다. slot 은 Attachments.ALL 의 번호. 그 부착물을 끼우거나(같은 칸이면 바꿔) 빼기 */
public record AttachActionPayload(int slot) implements CustomPayload {
	public static final CustomPayload.Id<AttachActionPayload> ID = new CustomPayload.Id<>(FryingPanMod.id("attach_action"));
	public static final PacketCodec<RegistryByteBuf, AttachActionPayload> CODEC =
			PacketCodec.tuple(PacketCodecs.VAR_INT, AttachActionPayload::slot, AttachActionPayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
