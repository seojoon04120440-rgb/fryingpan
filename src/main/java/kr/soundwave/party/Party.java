package kr.soundwave.party;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * 파티: 같은 파티원끼리는 서로 다치게 할 수 없다 (이 모드의 무기뿐 아니라 칼·활·펫 공격까지 모두).
 * 악기 소리를 들은 파티원은 회복된다 (kr.soundwave.Instruments).
 * 파티 정보는 서버 메모리에만 있어서 서버를 다시 켜면 풀린다.
 */
public final class Party {
	public static final int MAX = 8;
	/** 초대는 60초 동안 유효 */
	public static final int INVITE_TICKS = 1200;

	static final class Group {
		UUID leader;
		final LinkedHashSet<UUID> members = new LinkedHashSet<>();
	}

	private static final Map<UUID, Group> BY_MEMBER = new HashMap<>();
	/** 초대받은 사람 → (초대한 사람 → 만료 틱) */
	private static final Map<UUID, Map<UUID, Integer>> INVITES = new HashMap<>();
	private static final Map<UUID, String> NAMES = new HashMap<>();
	/** 접속 목록에 없는 플레이어(테스트용 가짜 플레이어 등)도 찾을 수 있게 */
	private static final Map<UUID, WeakReference<PlayerEntity>> KNOWN = new HashMap<>();
	private static MinecraftServer server;
	private static int ticks;

	private Party() {
	}

	public static void register() {
		PayloadTypeRegistry.playC2S().register(PartyActionPayload.ID, PartyActionPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(PartySyncPayload.ID, PartySyncPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PartyActionPayload.ID,
				(payload, context) -> action(context.player(), payload.action(), payload.target()));
		ServerLifecycleEvents.SERVER_STARTED.register(s -> server = s);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			BY_MEMBER.clear();
			INVITES.clear();
			KNOWN.clear();
			server = null;
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, s) -> {
			server = s;
			track(handler.player);
			syncAll();
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, s) -> s.execute(Party::syncAll));
		ServerTickEvents.END_SERVER_TICK.register(s -> {
			server = s;
			if (++ticks % 10 == 0) {
				expireInvites();
				syncAll();
			}
		});
		// 파티원끼리의 공격은 막는다 (직접 공격, 화살 같은 투사체, 내 펫의 공격 모두).
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			Entity attacker = source.getAttacker();
			if (attacker instanceof TameableEntity pet && pet.getOwner() != null) {
				attacker = pet.getOwner();
			}
			return !(entity instanceof PlayerEntity && attacker instanceof PlayerEntity && attacker != entity
					&& allies(attacker, entity));
		});
	}

	// ------------------------------------------------------------------ 조회

	public static void track(PlayerEntity player) {
		KNOWN.put(player.getUuid(), new WeakReference<>(player));
		NAMES.put(player.getUuid(), player.getName().getString());
	}

	static PlayerEntity find(UUID id) {
		if (server != null) {
			ServerPlayerEntity online = server.getPlayerManager().getPlayer(id);
			if (online != null) {
				return online;
			}
		}
		WeakReference<PlayerEntity> ref = KNOWN.get(id);
		PlayerEntity player = ref == null ? null : ref.get();
		return player != null && !player.isRemoved() ? player : null;
	}

	/** 두 엔티티가 같은 파티의 플레이어인가 (내 펫도 나로 친다) */
	public static boolean allies(Entity a, Entity b) {
		if (a instanceof TameableEntity pet && pet.getOwner() != null) {
			a = pet.getOwner();
		}
		if (b instanceof TameableEntity pet && pet.getOwner() != null) {
			b = pet.getOwner();
		}
		if (!(a instanceof PlayerEntity) || !(b instanceof PlayerEntity) || a == b) {
			return false;
		}
		Group group = BY_MEMBER.get(a.getUuid());
		return group != null && group.members.contains(b.getUuid());
	}

	public static boolean inParty(PlayerEntity player) {
		return BY_MEMBER.containsKey(player.getUuid());
	}

	/** 같은 세계에서 range 블록 안에 있는 다른 파티원 */
	public static List<PlayerEntity> nearbyAllies(PlayerEntity player, double range) {
		Group group = BY_MEMBER.get(player.getUuid());
		List<PlayerEntity> list = new ArrayList<>();
		if (group == null) {
			return list;
		}
		for (UUID id : group.members) {
			PlayerEntity other = find(id);
			if (other != null && other != player && other.isAlive() && other.getWorld() == player.getWorld()
					&& other.squaredDistanceTo(player) <= range * range) {
				list.add(other);
			}
		}
		return list;
	}

	public static int size(PlayerEntity player) {
		Group group = BY_MEMBER.get(player.getUuid());
		return group == null ? 0 : group.members.size();
	}

	// ------------------------------------------------------------------ 동작

	static void action(ServerPlayerEntity player, int action, UUID target) {
		track(player);
		switch (action) {
			case PartyActionPayload.INVITE -> invite(player, target);
			case PartyActionPayload.ACCEPT -> accept(player, target);
			case PartyActionPayload.DECLINE -> decline(player, target);
			case PartyActionPayload.LEAVE -> leave(player);
			case PartyActionPayload.KICK -> kick(player, target);
			default -> {
			}
		}
		sync(player);
	}

	public static boolean invite(PlayerEntity from, UUID target) {
		track(from);
		PlayerEntity other = find(target);
		if (other == null || other == from || allies(from, other)) {
			return false;
		}
		Group group = BY_MEMBER.get(from.getUuid());
		if (group != null && group.members.size() >= MAX) {
			from.sendMessage(Text.translatable("party.soundwave.full").formatted(Formatting.RED), false);
			return false;
		}
		INVITES.computeIfAbsent(target, id -> new HashMap<>()).put(from.getUuid(), ticks + INVITE_TICKS);
		from.sendMessage(Text.translatable("party.soundwave.invited", other.getName()).formatted(Formatting.AQUA), false);
		other.sendMessage(Text.translatable("party.soundwave.invite_received", from.getName())
				.formatted(Formatting.GOLD), false);
		syncAll();
		return true;
	}

	public static boolean accept(PlayerEntity player, UUID inviter) {
		track(player);
		Map<UUID, Integer> mine = INVITES.get(player.getUuid());
		if (mine == null || mine.remove(inviter) == null) {
			return false;
		}
		PlayerEntity leader = find(inviter);
		if (leader == null) {
			return false;
		}
		return form(leader, player);
	}

	/** leader 의 파티(없으면 새로 만든다)에 member 를 넣는다. member 가 다른 파티에 있었으면 먼저 나온다. */
	public static boolean form(PlayerEntity leader, PlayerEntity member) {
		track(leader);
		track(member);
		Group group = BY_MEMBER.get(leader.getUuid());
		if (group != null && group.members.contains(member.getUuid())) {
			return true;
		}
		if (group != null && group.members.size() >= MAX) {
			member.sendMessage(Text.translatable("party.soundwave.full").formatted(Formatting.RED), false);
			return false;
		}
		if (BY_MEMBER.containsKey(member.getUuid())) {
			leave(member);
		}
		if (group == null) {
			group = new Group();
			group.leader = leader.getUuid();
			group.members.add(leader.getUuid());
			BY_MEMBER.put(leader.getUuid(), group);
		}
		group.members.add(member.getUuid());
		BY_MEMBER.put(member.getUuid(), group);
		INVITES.remove(member.getUuid());
		tell(group, Text.translatable("party.soundwave.joined", member.getName()).formatted(Formatting.GREEN));
		syncAll();
		return true;
	}

	public static void decline(PlayerEntity player, UUID inviter) {
		Map<UUID, Integer> mine = INVITES.get(player.getUuid());
		if (mine != null && mine.remove(inviter) != null) {
			PlayerEntity from = find(inviter);
			if (from != null) {
				from.sendMessage(Text.translatable("party.soundwave.declined", player.getName())
						.formatted(Formatting.GRAY), false);
			}
		}
		syncAll();
	}

	public static void leave(PlayerEntity player) {
		leave(player, false);
	}

	/** kicked 면 본인에게 "파티를 나왔습니다" 대신 "내보내졌습니다" 만 알린다. */
	private static void leave(PlayerEntity player, boolean kicked) {
		Group group = BY_MEMBER.remove(player.getUuid());
		if (group == null) {
			return;
		}
		group.members.remove(player.getUuid());
		player.sendMessage(Text.translatable(kicked ? "party.soundwave.kicked" : "party.soundwave.left_self")
				.formatted(kicked ? Formatting.RED : Formatting.GRAY), false);
		tell(group, Text.translatable("party.soundwave.left", player.getName()).formatted(Formatting.GRAY));
		if (group.members.size() <= 1) { // 혼자 남으면 파티가 풀린다.
			for (UUID id : group.members) {
				BY_MEMBER.remove(id);
			}
			tell(group, Text.translatable("party.soundwave.disbanded").formatted(Formatting.GRAY));
			group.members.clear();
		} else if (player.getUuid().equals(group.leader)) {
			group.leader = group.members.iterator().next();
			PlayerEntity next = find(group.leader);
			if (next != null) {
				tell(group, Text.translatable("party.soundwave.new_leader", next.getName()).formatted(Formatting.GOLD));
			}
		}
		syncAll();
	}

	public static void kick(PlayerEntity leader, UUID target) {
		Group group = BY_MEMBER.get(leader.getUuid());
		if (group == null || !leader.getUuid().equals(group.leader) || target.equals(leader.getUuid())
				|| !group.members.contains(target)) {
			return;
		}
		PlayerEntity other = find(target);
		if (other != null) {
			leave(other, true);
		} else { // 접속하지 않은 파티원
			group.members.remove(target);
			BY_MEMBER.remove(target);
			if (group.members.size() <= 1) {
				group.members.forEach(BY_MEMBER::remove);
				group.members.clear();
			}
			syncAll();
		}
	}

	private static void tell(Group group, Text text) {
		for (UUID id : group.members) {
			PlayerEntity p = find(id);
			if (p != null) {
				p.sendMessage(text, false);
			}
		}
	}

	private static void expireInvites() {
		Iterator<Map.Entry<UUID, Map<UUID, Integer>>> it = INVITES.entrySet().iterator();
		while (it.hasNext()) {
			Map<UUID, Integer> map = it.next().getValue();
			map.values().removeIf(expire -> expire < ticks);
			if (map.isEmpty()) {
				it.remove();
			}
		}
	}

	// ------------------------------------------------------------------ 동기화

	static void syncAll() {
		if (server == null) {
			return;
		}
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			sync(player);
		}
	}

	static void sync(ServerPlayerEntity player) {
		if (server == null || !ServerPlayNetworking.canSend(player, PartySyncPayload.ID)) {
			return;
		}
		List<PartySyncPayload.Member> members = new ArrayList<>();
		Group group = BY_MEMBER.get(player.getUuid());
		if (group != null) {
			for (UUID id : group.members) {
				PlayerEntity p = find(id);
				String name = p != null ? p.getName().getString() : NAMES.getOrDefault(id, "?");
				members.add(new PartySyncPayload.Member(id, name, p == null ? 0.0F : p.getHealth(),
						p == null ? 20.0F : p.getMaxHealth(), id.equals(group.leader), p != null));
			}
		}
		List<PartySyncPayload.Entry> invites = new ArrayList<>();
		Map<UUID, Integer> mine = INVITES.get(player.getUuid());
		if (mine != null) {
			for (UUID id : mine.keySet()) {
				invites.add(new PartySyncPayload.Entry(id, NAMES.getOrDefault(id, "?")));
			}
		}
		List<PartySyncPayload.Entry> candidates = new ArrayList<>();
		Set<UUID> mineSet = group == null ? Set.of() : group.members;
		for (ServerPlayerEntity other : server.getPlayerManager().getPlayerList()) {
			if (other != player && !mineSet.contains(other.getUuid())) {
				candidates.add(new PartySyncPayload.Entry(other.getUuid(), other.getName().getString()));
			}
		}
		ServerPlayNetworking.send(player, new PartySyncPayload(members, invites, candidates));
	}

	public static void clear() {
		BY_MEMBER.clear();
		INVITES.clear();
	}
}
