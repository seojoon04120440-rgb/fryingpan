package kr.relic.blade;

import java.util.EnumSet;
import java.util.Set;

import net.minecraft.util.Formatting;

/**
 * 진화 단계 정의 (단계 표). 새 단계의 수치·해금 능력·이름·성격은 여기 한 곳에서 바꾼다.
 *
 * <p>모델(3D)은 여기가 아니라 클라이언트의 {@code BladeModels} 에서 단계마다 연결한다.
 * 단계 번호({@link #level})와 모델 이름({@link #modelKey})만 맞추면 된다.
 *
 * <p>{@link #maxPrototypeLevel} 까지 진화할 수 있다. Lv.4 는 진화 순간의 전투 로그로 분기({@link EvolutionPath})가 정해진다.
 */
public enum BladeStage {
	/** Lv.1 불량 AI 코어 / 낡은 목검: 투박한 막 휘두르기, 데이터 흡수 */
	DORMANT(1, "dormant", "relic_blade_lv1", 200, 5.0, -2.9, Persona.HOSTILE, Formatting.DARK_RED, true,
			EnumSet.of(Ability.CRUDE_SWING, Ability.DATA_ABSORB)),
	/** Lv.2 각성 프로토콜 / 보강된 목검: 우클릭 패링, 3타째 약한 검기 */
	AWAKENED(2, "awakened", "relic_blade_lv2", 600, 7.0, -2.6, Persona.GRUDGING, Formatting.RED, true,
			EnumSet.of(Ability.DATA_ABSORB, Ability.PARRY, Ability.THIRD_HIT_WAVE)),
	/** Lv.3 오버드라이브 / 고출력 블레이드: 웅크리고 우클릭 전방 대시 참격, 타격마다 에너지 파동 */
	OVERDRIVE(3, "overdrive", "relic_blade_lv3", 1500, 9.0, -2.4, Persona.RIVAL, Formatting.AQUA, true,
			EnumSet.of(Ability.DATA_ABSORB, Ability.PARRY, Ability.THIRD_HIT_WAVE, Ability.DASH_SLASH, Ability.PULSE_ON_HIT)),
	/** Lv.4 최종 진화: 전투 성향으로 분기 ({@link EvolutionPath}), 분기별 궁극기와 패시브 */
	ASCENDED(4, "ascended", "relic_blade_lv4", 3000, 12.0, -2.2, Persona.PARTNER, Formatting.LIGHT_PURPLE, true,
			EnumSet.of(Ability.DATA_ABSORB, Ability.PARRY, Ability.THIRD_HIT_WAVE, Ability.DASH_SLASH, Ability.PULSE_ON_HIT,
					Ability.ULTIMATE)),
	/** Lv.5 각성: 분기의 최종 형태, 두 번째 궁극기 (웅크리고 X) */
	ZENITH(5, "zenith", "relic_blade_lv5", 0, 14.0, -2.0, Persona.PARTNER, Formatting.GOLD, true,
			EnumSet.of(Ability.DATA_ABSORB, Ability.PARRY, Ability.THIRD_HIT_WAVE, Ability.DASH_SLASH, Ability.PULSE_ON_HIT,
					Ability.ULTIMATE, Ability.ULTIMATE_TWO));

	/** 진화로 도달할 수 있는 최고 단계. 단계를 더 만들면 상수를 추가하고 이 값을 올린다. */
	public static final int maxPrototypeLevel = 5;

	public final int level;
	/** 번역 키·대사 파일에 쓰는 이름 */
	public final String key;
	/** 클라이언트 BladeModels 가 찾는 모델 이름 (geo/item/{modelKey}.geo.json) */
	public final String modelKey;
	/** 다음 단계까지 필요한 전투 데이터(XP). 마지막 단계는 0 */
	public final int xpToNext;
	/** 손에 들었을 때 공격력 (맨손 1 포함 전의 무기 몫) */
	public final double attackDamage;
	/** 공격 속도 보정 (기본 4.0 에 더함) */
	public final double attackSpeed;
	/** 대사 말투 */
	public final Persona persona;
	public final Formatting color;
	/** 능력이 실제 코드로 구현되어 있는가 */
	public final boolean implemented;
	private final Set<Ability> abilities;

	BladeStage(int level, String key, String modelKey, int xpToNext, double attackDamage, double attackSpeed, Persona persona,
			Formatting color, boolean implemented, EnumSet<Ability> abilities) {
		this.level = level;
		this.key = key;
		this.modelKey = modelKey;
		this.xpToNext = xpToNext;
		this.attackDamage = attackDamage;
		this.attackSpeed = attackSpeed;
		this.persona = persona;
		this.color = color;
		this.implemented = implemented;
		this.abilities = abilities;
	}

	public boolean has(Ability ability) {
		return abilities.contains(ability);
	}

	/** 다음 단계. 없으면 자기 자신 */
	public BladeStage next() {
		return this.ordinal() + 1 < values().length ? values()[this.ordinal() + 1] : this;
	}

	public boolean isLast() {
		return this.ordinal() == values().length - 1;
	}

	/** 프로토타입에서 이 단계에서 진화할 수 있는가 (다음 단계가 열려 있는가) */
	public boolean canEvolve() {
		return !isLast() && next().level <= maxPrototypeLevel;
	}

	public String translationKey() {
		return "stage.relicblade." + key;
	}

	public static BladeStage byLevel(int level) {
		for (BladeStage stage : values()) {
			if (stage.level == level) {
				return stage;
			}
		}
		return level < 1 ? DORMANT : ASCENDED;
	}

	/** 단계가 해금하는 능력 */
	public enum Ability {
		/** 투박한 막 휘두르기: 맞힐 때 넉백이 들쑥날쑥 */
		CRUDE_SWING,
		/** 전투 데이터 흡수 (XP 누적) */
		DATA_ABSORB,
		/** 우클릭 패링 */
		PARRY,
		/** 3타째 약한 검기 */
		THIRD_HIT_WAVE,
		/** 전방 대시 참격 (Lv.3) */
		DASH_SLASH,
		/** 타격 시 에너지 파동 추가 피해 (Lv.3) */
		PULSE_ON_HIT,
		/** 분기별 궁극기 (Lv.4) */
		ULTIMATE,
		/** 분기별 두 번째 궁극기 (Lv.5) */
		ULTIMATE_TWO
	}

	/** 말투 (대사 풀은 data/relicblade/blade_dialogue/lv{n}.json) */
	public enum Persona {
		/** 적대적, 신경질 (주인을 인정하지 않음) */
		HOSTILE,
		/** 마지못해 인정 */
		GRUDGING,
		/** 경쟁자, 도발적이지만 존중 */
		RIVAL,
		/** 동료 */
		PARTNER
	}
}
