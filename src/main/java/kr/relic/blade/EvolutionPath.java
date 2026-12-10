package kr.relic.blade;

import com.mojang.serialization.Codec;

/**
 * Lv.4 최종 진화 분기 (아직 구현 전: 정의와 판정만 있음).
 * 전투 로그에서 성향 점수를 매겨 가장 높은 쪽으로 진화한다.
 *
 * <p>분기를 추가하려면 상수를 하나 더 만들고 {@link #score} 에 계산을 넣는다.
 * 클라이언트 모델은 BladeModels 에서 "relic_blade_lv4_{key}" 로 찾는다.
 */
public enum EvolutionPath {
	/** 극딜·돌진: 치명타와 처치, 헛스윙도 두려워하지 않는 공격성 → 적혈 난무 */
	FURY("fury", "극딜·돌진", 0xFF2A3A),
	/** 패링·기동: 막고 받아치는 템포 → 정적의 영역 */
	TEMPO("tempo", "패링·기동", 0x7FF6FF),
	/** 속성 흡수: 데이터 흡수와 검기 (대상의 힘을 빨아들임) → 공허 포식 */
	ABSORB("absorb", "속성 흡수", 0xB060FF);

	public static final Codec<EvolutionPath> CODEC = Codec.STRING.xmap(EvolutionPath::byKey, path -> path.key);

	public final String key;
	/** 대사 자리표시자 {path} 에 들어가는 이름 (서버에는 번역 파일이 없어 여기 둔다) */
	public final String koName;
	public final int color;

	EvolutionPath(String key, String koName, int color) {
		this.key = key;
		this.koName = koName;
		this.color = color;
	}

	/** 분기마다 성향 비율 (0~1, 합 1). 음수 점수는 0 으로 */
	public static float[] shares(CombatLog log) {
		float[] s = new float[values().length];
		float total = 0;
		for (EvolutionPath path : values()) {
			s[path.ordinal()] = Math.max(0.0F, path.score(log));
			total += s[path.ordinal()];
		}
		for (int i = 0; i < s.length; i++) {
			s[i] = total <= 0 ? 1.0F / s.length : s[i] / total;
		}
		return s;
	}

	public static EvolutionPath byKey(String key) {
		for (EvolutionPath path : values()) {
			if (path.key.equals(key)) {
				return path;
			}
		}
		return FURY;
	}

	/** 이 분기의 성향 점수 */
	public float score(CombatLog log) {
		return switch (this) {
			case FURY -> log.crits() * 3.0F + log.kills() * 1.5F + log.dashes() * 2.0F + log.mashes() * 0.3F + log.hits() * 0.2F;
			case TEMPO -> log.parries() * 4.0F + log.perfectParries() * 6.0F + log.dashes() * 1.0F - log.hurt() * 0.5F;
			case ABSORB -> log.absorbs() * 1.5F + log.waves() * 3.0F + log.hurt() * 1.0F + log.kills() * 0.5F;
		};
	}

	/** 가장 높은 점수의 분기 (동점이면 앞쪽) */
	public static EvolutionPath decide(CombatLog log) {
		EvolutionPath best = FURY;
		float bestScore = Float.NEGATIVE_INFINITY;
		for (EvolutionPath path : values()) {
			float s = path.score(log);
			if (s > bestScore) {
				best = path;
				bestScore = s;
			}
		}
		return best;
	}
}
