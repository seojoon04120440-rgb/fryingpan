package kr.soundwave.party;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import kr.soundwave.SoundwaveMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/**
 * 서버 → 플레이어: 내 파티(체력 포함), 나에게 온 초대, 초대할 수 있는 접속자.
 */
public record PartySyncPayload(List<Member> members, List<Entry> invites, List<Entry> candidates)
		implements CustomPayload {
	public record Member(UUID id, String name, float health, float maxHealth, boolean leader, boolean online) {
	}

	public record Entry(UUID id, String name) {
	}

	public static final PartySyncPayload EMPTY = new PartySyncPayload(List.of(), List.of(), List.of());
	public static final CustomPayload.Id<PartySyncPayload> ID = new CustomPayload.Id<>(SoundwaveMod.id("party_sync"));
	public static final PacketCodec<RegistryByteBuf, PartySyncPayload> CODEC = PacketCodec.of(
			PartySyncPayload::write, PartySyncPayload::read);

	private static void write(PartySyncPayload value, RegistryByteBuf buf) {
		buf.writeVarInt(value.members().size());
		for (Member m : value.members()) {
			buf.writeUuid(m.id());
			buf.writeString(m.name(), 32);
			buf.writeFloat(m.health());
			buf.writeFloat(m.maxHealth());
			buf.writeBoolean(m.leader());
			buf.writeBoolean(m.online());
		}
		writeEntries(buf, value.invites());
		writeEntries(buf, value.candidates());
	}

	private static void writeEntries(RegistryByteBuf buf, List<Entry> entries) {
		buf.writeVarInt(entries.size());
		for (Entry e : entries) {
			buf.writeUuid(e.id());
			buf.writeString(e.name(), 32);
		}
	}

	private static List<Entry> readEntries(RegistryByteBuf buf) {
		int n = Math.min(buf.readVarInt(), 256);
		List<Entry> list = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			list.add(new Entry(buf.readUuid(), buf.readString(32)));
		}
		return list;
	}

	private static PartySyncPayload read(RegistryByteBuf buf) {
		int n = Math.min(buf.readVarInt(), 64);
		List<Member> members = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			members.add(new Member(buf.readUuid(), buf.readString(32), buf.readFloat(), buf.readFloat(),
					buf.readBoolean(), buf.readBoolean()));
		}
		List<Entry> invites = readEntries(buf);
		List<Entry> candidates = readEntries(buf);
		return new PartySyncPayload(members, invites, candidates);
	}

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
