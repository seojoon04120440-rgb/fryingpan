package kr.relic.dialogue;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 한 단계의 대사 풀 (data/relicblade/blade_dialogue/lv{n}.json 하나).
 *
 * @param level 단계 번호
 * @param glitch 이 단계의 기본 말투에 잡음 효과를 넣는가
 * @param lines 상황별 대사
 */
public record DialoguePool(int level, boolean glitch, Map<DialogueTrigger, List<Line>> lines) {
	/** 대사 한 줄. weight 가 클수록 자주 나온다. glitch 가 null 이면 풀의 기본값 */
	public record Line(String text, int weight, Boolean glitch) {
		public boolean glitchOr(boolean fallback) {
			return glitch == null ? fallback : glitch;
		}
	}

	public static DialoguePool empty(int level) {
		return new DialoguePool(level, false, new EnumMap<>(DialogueTrigger.class));
	}

	public List<Line> get(DialogueTrigger trigger) {
		return lines.getOrDefault(trigger, List.of());
	}
}
