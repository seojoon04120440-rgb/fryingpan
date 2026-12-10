package kr.relic.dialogue;

/**
 * 대사가 나오는 상황. JSON 의 키 이름({@link #key})으로 대사 풀을 찾는다.
 *
 * <p>cooldown: 같은 상황 대사가 다시 나오기까지 최소 틱.
 * chance: 상황이 생겼을 때 실제로 말할 확률 (전부 말하면 시끄럽다).
 * urgent: 전체 대사 간격(BladeConfig.DIALOGUE_GLOBAL_GAP)을 무시하고 끼어든다.
 * script: 풀에서 하나를 고르지 않고 적힌 순서대로 전부 말한다 (부팅, 진화).
 */
public enum DialogueTrigger {
	BOOT("boot", 0, 1.0F, true, true),
	POKE("poke", 60, 1.0F, false, false),
	IDLE("idle", 20 * 120, 1.0F, false, false),
	HIT("hit", 200, 0.12F, false, false),
	MASH("mash", 300, 0.6F, false, false),
	WHIFF_STREAK("whiff_streak", 240, 1.0F, false, false),
	CRIT("crit", 160, 0.6F, false, false),
	KILL("kill", 140, 0.45F, false, false),
	KILL_STREAK("kill_streak", 400, 1.0F, true, false),
	HURT("hurt", 240, 0.25F, false, false),
	LOW_HEALTH("low_health", 600, 1.0F, true, false),
	PARRY("parry", 120, 0.5F, false, false),
	PERFECT_PARRY("perfect_parry", 200, 0.8F, true, false),
	WAVE("wave", 300, 0.5F, false, false),
	EVOLVE_READY("evolve_ready", 20 * 60, 1.0F, true, false),
	EVOLVE_START("evolve_start", 0, 1.0F, true, false),
	EVOLVE_DONE("evolve_done", 0, 1.0F, true, true),
	SWITCH_AWAY("switch_away", 600, 0.35F, false, false),
	RETURN("return", 600, 0.7F, false, false),
	RESPAWN("respawn", 200, 1.0F, true, false),
	// 0.2.0: Lv.3·Lv.4
	DASH("dash", 200, 0.4F, false, false),
	ULT("ult", 0, 1.0F, true, false),
	ULT_READY("ult_ready", 600, 0.7F, false, false);

	public final String key;
	public final int cooldown;
	public final float chance;
	public final boolean urgent;
	public final boolean script;

	DialogueTrigger(String key, int cooldown, float chance, boolean urgent, boolean script) {
		this.key = key;
		this.cooldown = cooldown;
		this.chance = chance;
		this.urgent = urgent;
		this.script = script;
	}

	public static DialogueTrigger byKey(String key) {
		for (DialogueTrigger trigger : values()) {
			if (trigger.key.equals(key)) {
				return trigger;
			}
		}
		return null;
	}
}
