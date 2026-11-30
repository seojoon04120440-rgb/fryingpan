package kr.fryingpan;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * F 특수공격의 남은 재사용 시간을 화면에 보여 주기 위한 기록.
 * 실제로 쓸 수 있는지는 각 무기가 판단하고, 여기서는 알려 주기만 한다.
 */
public final class SkillCooldowns {
	private record Entry(int readyAt, int total, boolean persists) {
	}

	private static final Map<UUID, Map<Item, Entry>> ENTRIES = new HashMap<>();

	private SkillCooldowns() {
	}

	static void register() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.getPlayer()));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> sync(newPlayer));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> ENTRIES.clear());
	}

	/** persists: 죽거나 다시 접속해도 이 쿨타임이 남는 무기인지 */
	static void start(PlayerEntity player, Item weapon, int ticks, boolean persists) {
		if (player.getServer() == null || ticks <= 0) {
			return;
		}
		ENTRIES.computeIfAbsent(player.getUuid(), uuid -> new HashMap<>())
				.put(weapon, new Entry(player.getServer().getTicks() + ticks, ticks, persists));
		send(player, new SkillCooldownPayload(Item.getRawId(weapon), ticks, ticks));
	}

	/** 남은 틱. 쓸 수 있으면 0 */
	public static int remaining(PlayerEntity player, Item weapon) {
		Map<Item, Entry> entries = ENTRIES.get(player.getUuid());
		Entry entry = entries == null ? null : entries.get(weapon);
		return entry == null || player.getServer() == null ? 0
				: Math.max(0, entry.readyAt() - player.getServer().getTicks());
	}

	/** 접속했거나 다시 살아났을 때: 화면을 비우고 남아 있는 것만 다시 알려 준다. */
	private static void sync(ServerPlayerEntity player) {
		send(player, SkillCooldownPayload.CLEAR);
		Map<Item, Entry> entries = ENTRIES.get(player.getUuid());
		if (entries == null || player.getServer() == null) {
			return;
		}
		int now = player.getServer().getTicks();
		entries.values().removeIf(entry -> !entry.persists() || entry.readyAt() <= now);
		entries.forEach((weapon, entry) -> send(player,
				new SkillCooldownPayload(Item.getRawId(weapon), entry.readyAt() - now, entry.total())));
	}

	private static void send(PlayerEntity player, SkillCooldownPayload payload) {
		if (player instanceof ServerPlayerEntity server && server.networkHandler != null
				&& ServerPlayNetworking.canSend(server, SkillCooldownPayload.ID)) {
			ServerPlayNetworking.send(server, payload);
		}
	}
}
