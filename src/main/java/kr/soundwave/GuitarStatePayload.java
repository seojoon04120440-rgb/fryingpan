package kr.soundwave;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/**
 * 서버 → 연주자: 화면 표시용 상태.
 * @param chord 다음에 칠 코드 (0=E5 … 5=B5)
 * @param flags 1 = 다음 코드가 옥타브 구체
 * @param pinch 피치 하모닉스 남은 대기(틱)
 * @param solo 오버드라이브 솔로 남은 대기(틱)
 * @param playing 솔로 남은 연주 시간(틱)
 */
public record GuitarStatePayload(int chord, int tension, int flags, int pinch, int solo, int playing)
		implements CustomPayload {
	public static final CustomPayload.Id<GuitarStatePayload> ID = new CustomPayload.Id<>(SoundwaveMod.id("state"));
	public static final PacketCodec<RegistryByteBuf, GuitarStatePayload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, GuitarStatePayload::chord,
			PacketCodecs.VAR_INT, GuitarStatePayload::tension,
			PacketCodecs.VAR_INT, GuitarStatePayload::flags,
			PacketCodecs.VAR_INT, GuitarStatePayload::pinch,
			PacketCodecs.VAR_INT, GuitarStatePayload::solo,
			PacketCodecs.VAR_INT, GuitarStatePayload::playing,
			GuitarStatePayload::new);

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
