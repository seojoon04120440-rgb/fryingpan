package kr.relic.dialogue;

import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import kr.relic.RelicMod;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;

/**
 * 대사 JSON 읽기. 데이터팩(data/{아무 이름공간}/blade_dialogue/*.json)으로 대사를 바꾸거나 더할 수 있다.
 * /reload 하면 다시 읽는다.
 *
 * <pre>
 * {
 *   "level": 1,              // 어느 단계의 대사인가
 *   "path": "fury",          // (Lv.4) 이 분기 전용 대사. 없는 상황은 분기 없는 lv4 풀 → 아래 단계 순으로 찾는다
 *   "glitch": true,          // 기본 잡음 효과
 *   "replace": false,        // true 면 같은 단계의 앞서 읽은 대사를 버리고 이 파일로 바꿈 (데이터팩용)
 *   "lines": {
 *     "kill": ["문자열", {"text": "문자열", "weight": 3, "glitch": false}],
 *     "boot": ["순서대로 전부 말함", "..."],
 *     "kill+3": ["유대 '신뢰'(3단계)부터 섞여 나오는 대사"]
 *   }
 * }
 * </pre>
 * 자리표시자: {player} 주인 이름, {kills} 처치 수, {whiffs} 헛스윙 수, {hits} 적중 수, {xp} {need} 게이지, {percent},
 * {path} 분기 이름(Lv.4 는 정해진 분기, 그 전에는 지금 성향), {lean} 그 성향 비율(%)
 */
public final class DialogueLoader implements SimpleSynchronousResourceReloadListener {
	public static final String FOLDER = "blade_dialogue";

	private DialogueLoader() {
	}

	public static void register() {
		ResourceManagerHelper.get(ResourceType.SERVER_DATA).registerReloadListener(new DialogueLoader());
	}

	@Override
	public Identifier getFabricId() {
		return RelicMod.id(FOLDER);
	}

	@Override
	public void reload(ResourceManager manager) {
		Map<String, DialoguePool> pools = new TreeMap<>();
		Map<Identifier, Resource> found = new TreeMap<>(manager.findResources(FOLDER, id -> id.getPath().endsWith(".json")));
		int count = 0;
		for (Map.Entry<Identifier, Resource> entry : found.entrySet()) {
			try (Reader reader = entry.getValue().getReader()) {
				JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
				DialoguePool parsed = parse(root);
				boolean replace = root.has("replace") && root.get("replace").getAsBoolean();
				DialoguePool old = pools.get(parsed.key());
				pools.put(parsed.key(), replace || old == null ? parsed : merge(old, parsed));
				count += parsed.lines().values().stream().mapToInt(List::size).sum();
			} catch (Exception e) {
				RelicMod.LOG.error("대사 파일을 읽지 못함: {}", entry.getKey(), e);
			}
		}
		DialogueManager.setPools(pools);
		RelicMod.LOG.info("검의 대사 {}줄을 읽었습니다 (단계 {}개)", count, pools.size());
	}

	public static DialoguePool parse(JsonObject root) {
		int level = root.has("level") ? root.get("level").getAsInt() : 1;
		java.util.Optional<kr.relic.blade.EvolutionPath> path = root.has("path")
				? java.util.Optional.of(kr.relic.blade.EvolutionPath.byKey(root.get("path").getAsString()))
				: java.util.Optional.empty();
		boolean glitch = root.has("glitch") && root.get("glitch").getAsBoolean();
		Map<DialogueTrigger, List<DialoguePool.Line>> lines = new EnumMap<>(DialogueTrigger.class);
		if (root.has("lines")) {
			for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("lines").entrySet()) {
				String key = e.getKey();
				int minBond = 0;
				int plus = key.indexOf('+');
				if (plus > 0) {
					minBond = Integer.parseInt(key.substring(plus + 1).trim());
					key = key.substring(0, plus);
				}
				DialogueTrigger trigger = DialogueTrigger.byKey(key);
				if (trigger == null) {
					RelicMod.LOG.warn("모르는 대사 상황 '{}' (단계 {})", e.getKey(), level);
					continue;
				}
				List<DialoguePool.Line> list = new ArrayList<>(lines.getOrDefault(trigger, List.of()));
				JsonArray array = e.getValue().getAsJsonArray();
				for (JsonElement item : array) {
					if (item.isJsonPrimitive()) {
						list.add(new DialoguePool.Line(item.getAsString(), 1, null, minBond));
					} else {
						JsonObject o = item.getAsJsonObject();
						list.add(new DialoguePool.Line(o.get("text").getAsString(),
								o.has("weight") ? Math.max(1, o.get("weight").getAsInt()) : 1,
								o.has("glitch") ? o.get("glitch").getAsBoolean() : null, minBond));
					}
				}
				lines.put(trigger, List.copyOf(list));
			}
		}
		return new DialoguePool(level, path, glitch, lines);
	}

	private static DialoguePool merge(DialoguePool a, DialoguePool b) {
		Map<DialogueTrigger, List<DialoguePool.Line>> lines = new EnumMap<>(DialogueTrigger.class);
		lines.putAll(a.lines());
		b.lines().forEach((trigger, list) -> {
			List<DialoguePool.Line> merged = new ArrayList<>(lines.getOrDefault(trigger, List.of()));
			merged.addAll(list);
			lines.put(trigger, List.copyOf(merged));
		});
		return new DialoguePool(a.level(), a.path(), a.glitch() || b.glitch(), lines);
	}
}
