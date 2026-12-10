package kr.relic.dialogue;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import kr.relic.blade.BladeConfig;
import kr.relic.blade.BladeData;
import kr.relic.net.RelicNet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.random.Random;

/**
 * 대사 매니저: 상황(트리거)이 생기면 쿨타임·확률·우선순위를 보고, 단계에 맞는 풀에서 한 줄을 골라 보낸다.
 *
 * <p>대사 내용은 코드에 없다. 전부 data/relicblade/blade_dialogue/lv{n}.json 에 있고
 * {@link DialogueLoader} 가 읽어 {@link #setPools} 로 넣는다. 어떤 단계에 그 상황 대사가 없으면
 * 바로 아래 단계의 대사를 쓴다 (Lv.3 대사를 아직 안 썼으면 Lv.2 말투로 말함).
 */
public final class DialogueManager {
	private static volatile Map<String, DialoguePool> pools = new TreeMap<>();
	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Random RANDOM = Random.create();

	/** 한 사람의 대사 상태 (저장하지 않음: 다시 접속하면 쿨타임이 풀린다) */
	private static final class State {
		long lastAny = -100000;
		final Map<DialogueTrigger, Long> last = new EnumMap<>(DialogueTrigger.class);
		final Map<DialogueTrigger, String> lastText = new EnumMap<>(DialogueTrigger.class);
		/** 대본(순서대로 말하는 줄): 보낼 시각과 내용 */
		final Deque<Queued> queue = new ArrayDeque<>();
	}

	private record Queued(long at, int stage, String speaker, String text, int ticks, int style) {
	}

	private DialogueManager() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(DialogueManager::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATES.remove(handler.player.getUuid()));
	}

	public static void setPools(Map<String, DialoguePool> loaded) {
		pools = new TreeMap<>(loaded);
	}

	public static Map<String, DialoguePool> pools() {
		return pools;
	}

	/** 이 단계에서 쓸 대사 목록 (없으면 아래 단계로 내려가며 찾음) */
	public static List<DialoguePool.Line> linesFor(int level, DialogueTrigger trigger) {
		return linesFor(level, java.util.Optional.empty(), trigger, 0);
	}

	public static List<DialoguePool.Line> linesFor(int level, java.util.Optional<kr.relic.blade.EvolutionPath> path,
			DialogueTrigger trigger) {
		return linesFor(level, path, trigger, 0);
	}

	/**
	 * 단계마다 분기 전용 풀 → 그 단계 공통 풀, 위 단계부터 아래로 내려가며, 이 유대 단계에서 말할 수 있는 대사가 있는 첫 풀.
	 * 돌려주는 목록에는 더 높은 유대 단계 대사도 섞여 있으니 고를 때 거른다.
	 */
	public static List<DialoguePool.Line> linesFor(int level, java.util.Optional<kr.relic.blade.EvolutionPath> path,
			DialogueTrigger trigger, int bondTier) {
		for (int l = level; l >= 1; l--) {
			if (path.isPresent()) {
				DialoguePool branch = pools.get(DialoguePool.key(l, path));
				if (branch != null && usable(branch.get(trigger), bondTier)) {
					return branch.get(trigger);
				}
			}
			DialoguePool pool = pools.get(Integer.toString(l));
			if (pool != null && usable(pool.get(trigger), bondTier)) {
				return pool.get(trigger);
			}
		}
		return List.of();
	}

	private static boolean usable(List<DialoguePool.Line> lines, int bondTier) {
		for (DialoguePool.Line line : lines) {
			if (line.minBond() <= bondTier) {
				return true;
			}
		}
		return false;
	}

	public static List<DialoguePool.Line> linesFor(BladeData data, DialogueTrigger trigger) {
		return linesFor(data.level(), data.path(), trigger, data.bondTier());
	}

	private static boolean glitchFor(BladeData data) {
		DialoguePool pool = data.path().map(p -> pools.get(DialoguePool.key(data.level(), data.path()))).orElse(null);
		if (pool == null) {
			pool = pools.get(Integer.toString(data.level()));
		}
		return pool != null && pool.glitch();
	}

	/**
	 * 상황 대사. 말했으면 true.
	 * 쿨타임·확률·전체 간격을 통과해야 하고, 대본 대사가 남아 있으면 끼어들지 않는다.
	 */
	public static boolean say(ServerPlayerEntity player, BladeData data, DialogueTrigger trigger) {
		long now = now(player);
		State state = STATES.computeIfAbsent(player.getUuid(), id -> new State());
		if (!state.queue.isEmpty() && !trigger.script) {
			return false;
		}
		Long last = state.last.get(trigger);
		if (last != null && now - last < trigger.cooldown) {
			return false;
		}
		if (!trigger.urgent && now - state.lastAny < BladeConfig.DIALOGUE_GLOBAL_GAP) {
			return false;
		}
		if (trigger.chance < 1.0F && RANDOM.nextFloat() >= trigger.chance) {
			// 확률에서 떨어져도 쿨타임의 절반은 기다리게 해 매번 굴리지 않는다
			state.last.put(trigger, now - trigger.cooldown / 2);
			return false;
		}
		if (trigger.script) {
			return script(player, data, trigger, 0);
		}
		List<DialoguePool.Line> lines = linesFor(data, trigger);
		DialoguePool.Line line = pick(lines, state.lastText.get(trigger), data.bondTier());
		if (line == null) {
			return false;
		}
		state.last.put(trigger, now);
		state.lastAny = now;
		state.lastText.put(trigger, line.text());
		String text = format(line.text(), player, data);
		send(player, data, text, styleOf(line, data));
		return true;
	}

	/**
	 * 대본: 이 상황의 대사를 적힌 순서대로 전부, 앞 줄이 다 읽힐 시간을 두고 보낸다.
	 * delay 틱 뒤에 첫 줄.
	 */
	public static boolean script(ServerPlayerEntity player, BladeData data, DialogueTrigger trigger, int delay) {
		List<DialoguePool.Line> lines = linesFor(data, trigger);
		if (lines.isEmpty()) {
			return false;
		}
		long now = now(player);
		State state = STATES.computeIfAbsent(player.getUuid(), id -> new State());
		state.queue.clear();
		long at = now + delay;
		for (DialoguePool.Line line : lines) {
			if (line.minBond() > data.bondTier()) {
				continue;
			}
			String text = format(line.text(), player, data);
			int ticks = readTicks(text);
			state.queue.add(new Queued(at, data.level(), data.speaker(), text, ticks, styleOf(line, data)));
			at += ticks + 6;
		}
		state.last.put(trigger, now);
		state.lastAny = at;
		return true;
	}

	/** 시스템 메시지 (대사 풀과 상관없이 바로). key 는 번역 키, argKey 는 그 안에 넣을 번역 키(없으면 null) */
	public static void system(ServerPlayerEntity player, int level, String key, @Nullable String argKey) {
		RelicNet.send(player, new RelicNet.DialoguePayload(level, "SYSTEM", argKey == null ? key : key + "|" + argKey, 70,
				RelicNet.DialoguePayload.SYSTEM | RelicNet.DialoguePayload.GLITCH | RelicNet.DialoguePayload.TRANSLATE));
	}

	/** 대본이 남아 있는가 (컷신 중 다른 대사를 막을 때) */
	public static boolean busy(ServerPlayerEntity player) {
		State state = STATES.get(player.getUuid());
		return state != null && !state.queue.isEmpty();
	}

	public static void clear(ServerPlayerEntity player) {
		STATES.remove(player.getUuid());
	}

	private static void tick(MinecraftServer server) {
		if (STATES.isEmpty()) {
			return;
		}
		long now = server.getTicks();
		for (Map.Entry<UUID, State> entry : STATES.entrySet()) {
			Deque<Queued> queue = entry.getValue().queue;
			if (queue.isEmpty()) {
				continue;
			}
			ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
			if (player == null) {
				queue.clear();
				continue;
			}
			while (!queue.isEmpty() && queue.peekFirst().at() <= now) {
				Queued q = queue.pollFirst();
				RelicNet.send(player, new RelicNet.DialoguePayload(q.stage(), q.speaker(), q.text(), q.ticks(), q.style()));
			}
		}
	}

	private static void send(ServerPlayerEntity player, BladeData data, String text, int style) {
		RelicNet.send(player, new RelicNet.DialoguePayload(data.level(), data.speaker(), text, readTicks(text), style));
	}

	/** 읽는 데 걸리는 시간: 기본 2초 + 글자당 0.08초 (최대 7초) */
	public static int readTicks(String text) {
		return Math.min(140, 40 + Math.round(text.length() * 1.6F));
	}

	private static int styleOf(DialoguePool.Line line, BladeData data) {
		return line.glitchOr(glitchFor(data)) ? RelicNet.DialoguePayload.GLITCH : 0;
	}

	@Nullable
	static DialoguePool.Line pick(List<DialoguePool.Line> all, @Nullable String avoid, int bondTier) {
		List<DialoguePool.Line> lines = all.stream().filter(l -> l.minBond() <= bondTier).toList();
		if (lines.isEmpty()) {
			return null;
		}
		int total = 0;
		for (DialoguePool.Line line : lines) {
			if (lines.size() == 1 || !line.text().equals(avoid)) {
				total += weight(line);
			}
		}
		int roll = RANDOM.nextInt(Math.max(1, total));
		for (DialoguePool.Line line : lines) {
			if (lines.size() > 1 && line.text().equals(avoid)) {
				continue;
			}
			roll -= weight(line);
			if (roll < 0) {
				return line;
			}
		}
		return lines.get(0);
	}

	/** 높은 유대 단계 대사일수록 자주 (단계 +1 배) */
	private static int weight(DialoguePool.Line line) {
		return line.weight() * (1 + line.minBond());
	}

	public static String format(String text, ServerPlayerEntity player, BladeData data) {
		int need = data.stage().xpToNext;
		return text.replace("{player}", player.getName().getString())
				.replace("{name}", data.speaker())
				.replace("{bond}", kr.relic.blade.Bond.KO_NAMES[data.bondTier()])
				.replace("{kills}", Integer.toString(data.log().kills()))
				.replace("{whiffs}", Integer.toString(data.log().whiffs()))
				.replace("{hits}", Integer.toString(data.log().hits()))
				.replace("{xp}", Integer.toString(data.xp()))
				.replace("{need}", Integer.toString(need))
				.replace("{percent}", Integer.toString(Math.round(data.gauge() * 100)))
				.replace("{path}", data.pathOrLeaning().koName)
				.replace("{lean}", Integer.toString(Math.round(
						kr.relic.blade.EvolutionPath.shares(data.log())[data.pathOrLeaning().ordinal()] * 100)));
	}

	private static long now(ServerPlayerEntity player) {
		return player.getServer() == null ? 0 : player.getServer().getTicks();
	}
}
