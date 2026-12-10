package kr.relic.dialogue;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import kr.relic.blade.EvolutionPath;

/**
 * 한 단계의 대사 풀 (data/relicblade/blade_dialogue/lv{n}.json 하나).
 *
 * @param level 단계 번호
 * @param path Lv.4 분기 전용 풀이면 그 분기 (lv4_fury.json 등), 아니면 비어 있음
 * @param glitch 이 단계의 기본 말투에 잡음 효과를 넣는가
 * @param lines 상황별 대사
 */
public record DialoguePool(int level, Optional<EvolutionPath> path, boolean glitch, Map<DialogueTrigger, List<Line>> lines) {
	/** 풀을 찾는 열쇠: "4" 또는 "4:fury" */
	public static String key(int level, Optional<EvolutionPath> path) {
		return path.map(p -> level + ":" + p.key).orElse(Integer.toString(level));
	}

	public String key() {
		return key(level, path);
	}

	/**
	 * 대사 한 줄. weight 가 클수록 자주 나온다. glitch 가 null 이면 풀의 기본값.
	 * minBond: 이 유대 단계부터 나온다 (JSON 의 "kill+3" 같은 키). 높은 단계 대사일수록 더 자주 고른다.
	 */
	public record Line(String text, int weight, Boolean glitch, int minBond) {
		public Line(String text, int weight, Boolean glitch) {
			this(text, weight, glitch, 0);
		}

		public boolean glitchOr(boolean fallback) {
			return glitch == null ? fallback : glitch;
		}
	}

	public static DialoguePool empty(int level) {
		return new DialoguePool(level, Optional.empty(), false, new EnumMap<>(DialogueTrigger.class));
	}

	public List<Line> get(DialogueTrigger trigger) {
		return lines.getOrDefault(trigger, List.of());
	}
}
