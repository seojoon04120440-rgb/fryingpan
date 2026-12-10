package kr.relic.blade;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import kr.relic.dialogue.DialogueManager;
import kr.relic.dialogue.DialogueTrigger;
import kr.relic.net.RelicNet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * 스타일 랭크: 검이 주인의 싸움을 평가한다 (D → C → B → A → S → SS → SSS).
 * 여러 가지 기술을 섞을수록 빨리 오르고, 같은 동작만 되풀이하면 점수가 깎이며, 맞거나 3초 쉬면 떨어진다.
 * 랭크가 높을수록 전투 데이터(XP)가 더 쌓인다 (랭크당 +10%, SSS +60%).
 */
public final class StyleMeter {
	public static final String[] RANKS = {"D", "C", "B", "A", "S", "SS", "SSS"};
	public static final float[] THRESHOLDS = {0, 20, 45, 75, 110, 150, 200};
	public static final float MAX = 240;
	/** 마지막 동작 뒤 이 틱이 지나면 줄기 시작 */
	public static final int DECAY_DELAY = 60;
	public static final float DECAY_PER_TICK = 0.6F;
	/** 맞으면 이만큼만 남는다 */
	public static final float HIT_KEEP = 0.65F;

	/** 점수 주는 동작 */
	public enum Act {
		HIT(5), CRIT(10), KILL(12), PARRY(10), PERFECT(18), DASH(8), WAVE(10), PULSE(3), PLUNGE(15), IAI(20), COUNTER(15),
		LINK(12), ULT(30);

		public final float points;

		Act(float points) {
			this.points = points;
		}
	}

	static final class State {
		float points;
		int rank;
		int combo;
		long lastAct = -1000;
		long lastSync;
		boolean announcedS;
		boolean announcedSss;
		final Deque<Act> recent = new ArrayDeque<>();
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private StyleMeter() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(StyleMeter::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
	}

	static State state(ServerPlayerEntity player) {
		return STATES.computeIfAbsent(player.getUuid(), id -> new State());
	}

	public static int rank(ServerPlayerEntity player) {
		State s = STATES.get(player.getUuid());
		return s == null ? 0 : s.rank;
	}

	public static float points(ServerPlayerEntity player) {
		State s = STATES.get(player.getUuid());
		return s == null ? 0 : s.points;
	}

	public static int rankOf(float points) {
		int r = 0;
		for (int i = 0; i < THRESHOLDS.length; i++) {
			if (points >= THRESHOLDS[i]) {
				r = i;
			}
		}
		return r;
	}

	/** XP 배율 (랭크당 +10%) */
	public static float xpBonus(ServerPlayerEntity player) {
		return rank(player) * 0.1F;
	}

	/** 동작 기록. 최근 3동작과 같으면 절반, 두 번 겹치면 1/4 */
	public static void add(ServerPlayerEntity player, Act act) {
		State s = state(player);
		long now = player.getServer() == null ? 0 : player.getServer().getTicks();
		int repeats = 0;
		for (Act a : s.recent) {
			if (a == act) {
				repeats++;
			}
		}
		float gain = act.points / (1 << Math.min(2, repeats));
		s.recent.addLast(act);
		while (s.recent.size() > 3) {
			s.recent.removeFirst();
		}
		s.points = Math.min(MAX, s.points + gain);
		s.combo = now - s.lastAct < DECAY_DELAY ? s.combo + 1 : 1;
		s.lastAct = now;
		update(player, s, now, true);
	}

	/** 맞았다: 점수가 깎인다 */
	public static void hurt(ServerPlayerEntity player) {
		State s = STATES.get(player.getUuid());
		if (s == null || s.points <= 0) {
			return;
		}
		s.points *= HIT_KEEP;
		s.combo = 0;
		update(player, s, player.getServer() == null ? 0 : player.getServer().getTicks(), true);
	}

	private static void update(ServerPlayerEntity player, State s, long now, boolean force) {
		int rank = rankOf(s.points);
		boolean changed = rank != s.rank;
		if (rank > s.rank) {
			ItemStack blade = BladeCombat.heldBlade(player);
			if (!blade.isEmpty()) {
				BladeData data = BladeProgress.get(blade);
				if (rank >= 6 && !s.announcedSss) {
					s.announcedSss = true;
					DialogueManager.say(player, data, DialogueTrigger.STYLE_SSS);
				} else if (rank >= 4 && !s.announcedS) {
					s.announcedS = true;
					BladeCombat.bond(player, blade, Bond.STYLE_S);
					DialogueManager.say(player, BladeProgress.get(blade), DialogueTrigger.STYLE_S);
				}
			}
		}
		if (rank < 4) {
			s.announcedS = false;
			s.announcedSss = false;
		}
		s.rank = rank;
		if (changed || force || now - s.lastSync > 10) {
			s.lastSync = now;
			float lo = THRESHOLDS[rank];
			float hi = rank + 1 < THRESHOLDS.length ? THRESHOLDS[rank + 1] : MAX;
			RelicNet.send(player, new RelicNet.StylePayload(rank, Math.min(1.0F, (s.points - lo) / Math.max(1.0F, hi - lo)), s.combo));
		}
	}

	private static void tick(MinecraftServer server) {
		if (STATES.isEmpty()) {
			return;
		}
		long now = server.getTicks();
		for (Map.Entry<UUID, State> entry : STATES.entrySet()) {
			State s = entry.getValue();
			if (s.points <= 0 || now - s.lastAct < DECAY_DELAY) {
				continue;
			}
			s.points = Math.max(0.0F, s.points - DECAY_PER_TICK);
			if (s.points <= 0) {
				s.combo = 0;
			}
			ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
			if (player != null && (now % 5 == 0 || s.points <= 0)) {
				update(player, s, now, false);
			}
		}
	}
}
